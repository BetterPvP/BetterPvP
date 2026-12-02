package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Optional;

/**
 * Whether something about the player stops them using a skill right now: slowness, levitation, liquid, silence or a
 * stun, each unless the skill allows it. Silence and stun also give way to a skill that ignores negative effects.
 */
@Singleton
public class SkillUseGates {

    /** The silence refusal, which the listener answers with a sound as well as the message. */
    static final String SILENCED = "champions.skill.silenced";

    /** What the gates read about a player, apart so a test can answer without a running server. */
    interface Conditions {
        boolean slowed(Player player);

        boolean levitating(Player player);

        boolean inLiquid(Player player);

        boolean silenced(Player player);

        boolean stunned(Player player);
    }

    private final Conditions conditions;

    @Inject
    SkillUseGates(EffectManager effectManager) {
        this(new Conditions() {
            @Override
            public boolean slowed(Player player) {
                return player.hasPotionEffect(PotionEffectType.SLOWNESS);
            }

            @Override
            public boolean levitating(Player player) {
                return player.hasPotionEffect(PotionEffectType.LEVITATION);
            }

            @Override
            public boolean inLiquid(Player player) {
                return Footing.isInLiquid(player);
            }

            @Override
            public boolean silenced(Player player) {
                return effectManager.hasEffect(player, EffectTypes.SILENCE);
            }

            @Override
            public boolean stunned(Player player) {
                return effectManager.hasEffect(player, EffectTypes.STUN);
            }
        });
    }

    SkillUseGates(Conditions conditions) {
        this.conditions = conditions;
    }

    /** The translation key of the first gate that refuses this use, or empty when none does. */
    Optional<String> refusal(Player player, IChampionsSkill skill) {
        if (!skill.canUseWhileSlowed() && conditions.slowed(player)) {
            return Optional.of("champions.skill.slowed");
        }
        if (!skill.canUseWhileLevitating() && conditions.levitating(player)) {
            return Optional.of("champions.skill.levitating");
        }
        if (!skill.canUseInLiquid() && conditions.inLiquid(player)) {
            return Optional.of("champions.skill.liquid");
        }
        if (skill.ignoreNegativeEffects()) {
            return Optional.empty();
        }
        if (!skill.canUseWhileSilenced() && conditions.silenced(player)) {
            return Optional.of(SILENCED);
        }
        if (!skill.canUseWhileStunned() && conditions.stunned(player)) {
            return Optional.of("champions.skill.stunned");
        }
        return Optional.empty();
    }
}
