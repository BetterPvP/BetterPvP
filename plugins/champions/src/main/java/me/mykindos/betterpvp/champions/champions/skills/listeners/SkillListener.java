package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionUseEvent;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedSkill;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Decides whether a skill use goes ahead: the disabled and impaired gates, then, for a skill on interactions, its own
 * gate behaviour and costs at {@code HIGH} and its start at {@code HIGHEST}, so every other listener of the use event
 * keeps its place in the order. Every skill runs on interactions (CLANS-228); their uses come from
 * {@code SkillInteraction}, and a player's skills are tracked in {@link SkillLoadoutListener}.
 */
@Singleton
public class SkillListener implements Listener {

    private final SkillUseGates gates;

    @Inject
    SkillListener(SkillUseGates gates) {
        this.gates = gates;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseSkill(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;

        if (event instanceof SkillInteractionUseEvent use && !use.payCosts()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFinishUseSkill(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;
        if (!(event instanceof SkillInteractionUseEvent use)) return;

        if (!use.activate()) {
            event.setCancelled(true);
        }

        final IChampionsSkill skill = event.getSkill();
        if (skill.displayWhenUsed()) {
            sendSkillUsed(event.getPlayer(), skill, event.getLevel());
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
}
