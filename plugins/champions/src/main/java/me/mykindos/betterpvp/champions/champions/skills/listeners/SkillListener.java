package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Data;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareArrowSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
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

    private final CooldownManager cooldownManager;
    private final EnergyService energyService;
    private final ChampionsSkillManager skillManager;
    private final SkillUseGates gates;

    private final Map<UUID, DelayedEntry> delayedCooldowns = new WeakHashMap<>();

    @Inject
    SkillListener(CooldownManager cooldownManager, EnergyService energyService, ChampionsSkillManager skillManager,
                  SkillUseGates gates) {
        this.cooldownManager = cooldownManager;
        this.energyService = energyService;
        this.skillManager = skillManager;
        this.gates = gates;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseSkill(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;
        // Spike (CLANS-225): an interaction-driven skill pays and activates inside its interaction
        if (event instanceof me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionUseEvent) return;

        final @NotNull Player player = event.getPlayer();
        final IChampionsSkill skill = event.getSkill();
        final int level = event.getLevel();

        if (!skill.canUse(player)) {
            event.setCancelled(true);
            return;
        }

        if (skill instanceof EnergySkill energySkill && !(skill instanceof ActiveToggleSkill)) {
            if (energySkill.getEnergy(level) > 0) {
                if (skill instanceof CooldownSkill cooldownSkill) {
                    if (cooldownManager.hasCooldown(player, skill.getName())) {
                        if (cooldownSkill.showCooldownFinished()) {
                            cooldownManager.informCooldown(player, skill.getName());
                        }
                        event.setCancelled(true);
                        return;
                    }
                }
                if (!energyService.use(player, skill.getName(), energySkill.getEnergy(level), true)) {
                    event.setCancelled(true);
                    return;
                }
            }

        }

        if (skill instanceof CooldownSkill cooldownSkill && !(skill instanceof PrepareArrowSkill)) {
            if (cooldownSkill.isDelayedSkill()) {

                // if they already have a cooldown, prevent as usual
                if (cooldownManager.hasCooldown(player, skill.getName())) {
                    if (cooldownSkill.showCooldownFinished()) {
                        cooldownManager.informCooldown(player, skill.getName());
                    }
                    event.setCancelled(true);
                    return;
                }

                // prevent spamming by cancelling if player is already tracked as using a delayed skill
                final @NotNull UUID id = player.getUniqueId();
                if (delayedCooldowns.containsKey(id)) {
                    event.setCancelled(true);
                    return;
                }

                // allow use but track for delayed cooldown processing
                delayedCooldowns.put(id, new DelayedEntry(cooldownSkill, level));
                // do not start cooldown now
            } else {
                if (!cooldownManager.use(player, skill.getName(), cooldownSkill.getCooldown(level),
                        cooldownSkill.showCooldownFinished(), true, cooldownSkill.isCancellable(), cooldownSkill::shouldDisplayActionBar, cooldownSkill.getPriority())) {
                    event.setCancelled(true);
                }
            }
        } else if (skill instanceof PrepareArrowSkill prepareArrowSkill) {
            if (cooldownManager.hasCooldown(player, skill.getName())) {

                if (prepareArrowSkill.showCooldownFinished()) {
                    UtilMessage.message(player, "core.prefix.cooldown", "champions.skill.cooldown",
                            skill.getDisplayName().color(NamedTextColor.GREEN),
                            Component.text(String.valueOf(Math.max(0, cooldownManager.getAbilityRecharge(player, skill.getName()).getRemaining())), NamedTextColor.GREEN));
                }
                event.setCancelled(true);
            }
        }

    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFinishUseSkill(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;
        // Spike (CLANS-225): an interaction-driven skill pays and activates inside its interaction
        if (event instanceof me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionUseEvent) return;

        Player player = event.getPlayer();
        IChampionsSkill skill = event.getSkill();
        int level = event.getLevel();

        if (skill instanceof InteractSkill interactSkill) {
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
        if (skill instanceof PrepareSkill) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.prepared",
                    skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));

        } else {
            if (!(skill instanceof ChannelSkill) && !(skill instanceof ActiveToggleSkill)) {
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
                cooldownManager.use(player,
                        delayed.skill.getName(),
                        delayed.skill.getCooldown(delayed.level),
                        delayed.skill.showCooldownFinished(),
                        true,
                        delayed.skill.isCancellable(),
                        delayed.skill::shouldDisplayActionBar,
                        delayed.skill.getPriority());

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
