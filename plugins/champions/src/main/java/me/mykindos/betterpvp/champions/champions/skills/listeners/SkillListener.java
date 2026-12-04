package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Data;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionUseEvent;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Decides whether a skill use goes ahead and what it costs: the disabled and impaired gates, energy, cooldowns
 * (including those that start once a skill ends), activation, and the toggles that run every tick. Clicks become
 * uses in {@link SkillActivationListener}, and a player's skills are tracked in {@link SkillLoadoutListener}.
 */
@Singleton
@CustomLog
public class SkillListener implements Listener {

    private final ChampionsSkillManager skillManager;
    private final SkillUseGates gates;
    private final SkillCosts costs;

    private final Map<UUID, DelayedEntry> delayedCooldowns = new WeakHashMap<>();

    @Inject
    SkillListener(ChampionsSkillManager skillManager, SkillUseGates gates, SkillCosts costs) {
        this.skillManager = skillManager;
        this.gates = gates;
        this.costs = costs;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseSkill(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;

        // A skill on interactions runs its own gate behaviour and costs, here, so they keep their place in the order
        if (event instanceof SkillInteractionUseEvent use) {
            if (!use.payCosts()) {
                event.setCancelled(true);
            }
            return;
        }

        final @NotNull Player player = event.getPlayer();
        final IChampionsSkill skill = event.getSkill();
        final int level = event.getLevel();

        if (!skill.canUse(player)) {
            event.setCancelled(true);
            return;
        }

        switch (costs.pay(player, skill, level)) {
            case REFUSED -> event.setCancelled(true);
            case PAID_COOLDOWN_LATER -> {
                // prevent spamming by cancelling if player is already tracked as using a delayed skill
                final @NotNull UUID id = player.getUniqueId();
                if (delayedCooldowns.containsKey(id)) {
                    event.setCancelled(true);
                    return;
                }

                // allow use but track for delayed cooldown processing; do not start the cooldown now
                delayedCooldowns.put(id, new DelayedEntry((CooldownSkill) skill, level));
            }
            case PAID -> {
                // the cooldown has started
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFinishUseSkill(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;

        Player player = event.getPlayer();
        IChampionsSkill skill = event.getSkill();
        int level = event.getLevel();

        if (event instanceof SkillInteractionUseEvent use) {
            if (!use.activate()) {
                event.setCancelled(true);
            }
        } else if (skill instanceof InteractSkill interactSkill) {
            if (!interactSkill.activate(player, level)) {
                event.setCancelled(true);
            }
        } else if (skill instanceof ToggleSkill toggleSkill) {
            toggleSkill.toggle(player, level);
        }

        if (skill.displayWhenUsed()) {
            sendSkillUsed(player, skill, level);
        }
    }

    private void sendSkillUsed(Player player, IChampionsSkill skill, int level) {
        if (skill instanceof PreparedSkill || skill instanceof PreparedArrowSkill) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.prepared",
                    skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));

        } else {
            if (!(skill instanceof ChannelledSkill) && !(skill instanceof ActiveToggledSkill)) {
                UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used",
                        skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUseSkillDisabled(PlayerUseSkillEvent event) {
        Player player = event.getPlayer();
        IChampionsSkill skill = event.getSkill();

        if (!skill.isEnabled()) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.disabled",
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            event.setCancelled(true);

        }
    }

    @EventHandler
    public void onUseSkillWhileImpaired(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;
        final Player player = event.getPlayer();
        final IChampionsSkill skill = event.getSkill();
        gates.refusal(player, skill).ifPresent(key -> {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), key,
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            if (key.equals(SkillUseGates.SILENCED)) {
                player.playSound(player.getLocation(), Sound.ENTITY_BAT_HURT, 1.0f, 1.0f);
            }
            event.setCancelled(true);
        });
    }

    @UpdateEvent
    public void processActiveToggleSkills() {
        skillManager.getObjects().values().forEach(skill -> {
            if (skill instanceof ActiveToggleSkill activeToggleSkill) {

                List<UUID> activeCopy = new ArrayList<>(activeToggleSkill.getActive());
                activeCopy.forEach(uuid -> {
                    Player player = Bukkit.getPlayer(uuid);
                    if (player != null) {
                        PlayerCanUseSkillEvent event = UtilServer.callEvent(new PlayerCanUseSkillEvent(player, activeToggleSkill));
                        if (event.isCancelled()) {
                            activeToggleSkill.cancel(player);
                            return;
                        }

                        if (!activeToggleSkill.process(player)) {
                            activeToggleSkill.cancel(player);
                        }
                    } else {
                        activeToggleSkill.getActive().remove(uuid);
                        activeToggleSkill.getUpdaterCooldowns().remove(uuid);
                    }
                });

            }
        });
    }

    /**
     * Process delayed cooldown skills, starting their cooldowns if the player is no longer using them.
     * <p>
     * Cleans up entries for offline or dead players, or if the player no longer can use the skill.
     */
    @UpdateEvent
    public void processDelayedCooldowns() {
        final Iterator<Map.Entry<UUID, DelayedEntry>> iterator = delayedCooldowns.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<UUID, DelayedEntry> entry = iterator.next();
            final @NotNull UUID uuid = entry.getKey();
            final @Nullable DelayedEntry delayed = entry.getValue();

            if (delayed == null) {
                iterator.remove();
                continue;
            }

            final @Nullable Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline() || player.isDead()) {
                iterator.remove();
                continue;
            }

            // if skill no longer usable by player, remove entry without starting cooldown
            if (!delayed.skill.canUse(player)) {
                iterator.remove();
                continue;
            }

            // if still using skill, skip; otherwise, start cooldown and remove entry
            if (!delayed.skill.isUsingSkill(player)) {
                costs.startCooldown(player, delayed.skill, delayed.level);

                iterator.remove();
            }
        }
    }

    /**
     * Helper class to store delayed cooldown skill entries.
     */
    @Data
    private static final class DelayedEntry {

        /**
         * The delayed cooldown skill.
         */
        final @NotNull CooldownSkill skill;

        /**
         * The level of the skill used.
         */
        final int level;
    }

}
