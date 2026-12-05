package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Bloodthirst (CLANS-299), the skill-specific override of Slash: any damage the assassin deals takes Slash's per-hit
 * reduction off its cooldown, not only melee hits and Slash's own. Arrows, other skills and item abilities count.
 * Damage over time (poison, bleed, fire) doesn't, so one bleed can't keep Slash ready.
 * <p>
 * The dash is Slash's own. Only the player with the crystal in their held sword gets this; everyone else's Slash is
 * Slash.
 */
public class BloodthirstInteraction extends WrappingSkillInteraction<Slash> {

    private final List<SkillInteraction<Slash>> background;

    public BloodthirstInteraction(@NotNull SlashInteraction slash) {
        super(slash);
        this.background = List.of(slash.rehoneOn(BloodthirstInteraction::counts));
    }

    @Override
    public @NotNull List<SkillInteraction<Slash>> getBackground() {
        return background;
    }

    /**
     * @return whether a hit the assassin deals takes time off Slash's cooldown: any but a damage-over-time tick
     */
    static boolean counts(@NotNull DamageEvent event) {
        final EntityDamageEvent.DamageCause cause = event.getBukkitCause();
        return cause != EntityDamageEvent.DamageCause.POISON
                && cause != EntityDamageEvent.DamageCause.WITHER
                && cause != EntityDamageEvent.DamageCause.FIRE
                && cause != EntityDamageEvent.DamageCause.FIRE_TICK
                && !event.hasReason("Bleed");
    }
}
