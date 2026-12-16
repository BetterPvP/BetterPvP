package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.MAGIC;

/**
 * Blood Pact (CLANS-220), the skill-specific override of Bloodshed: the use is Bloodshed's (speed for the warlock and
 * their allies, paid in health), and the health sacrificed is also dealt as damage, {@code damage} of it, shared
 * equally between the enemies within Bloodshed's radius. With no enemy in reach nothing is dealt.
 * <p>
 * The damage goes through the stat lookup ({@link SkillStat#DAMAGE}), so Potency raises it; the radius is Bloodshed's,
 * so Expanse widens it. The health check before the costs is Bloodshed's.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Bloodshed is Bloodshed.
 */
public class BloodPactInteraction extends SkillInteraction<Bloodshed> {

    private final BloodshedInteraction bloodshed;
    private final DamageEventProcessor damage;
    /** The share of the sacrificed health dealt as damage. */
    @Getter
    private final double damageShare;

    @AssistedInject
    public BloodPactInteraction(@Assisted @NotNull BloodshedInteraction bloodshed, @NotNull SkillLevelService levels,
                                @NotNull SkillCosts costs, @NotNull DamageEventProcessor damage,
                                @Assisted double damageShare) {
        super(bloodshed.getSkill(), InteractionInputs.RIGHT_CLICK, levels, costs);
        this.bloodshed = bloodshed;
        this.damage = damage;
        this.damageShare = damageShare;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull BloodPactInteraction create(@NotNull BloodshedInteraction bloodshed, double damageShare);
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return bloodshed.beforeCosts(player, level, context);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final double sacrificed = bloodshed.bloodshed(player, level);
        pact(player, level, sacrificed);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Deals the pact's damage for {@code sacrificed} health, split between the enemies in reach.
     *
     * @return the damage each enemy was dealt, 0 when there was no one to deal it to
     */
    double pact(@NotNull Player player, int level, double sacrificed) {
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        final List<LivingEntity> enemies = UtilEntity.getNearbyEnemies(player, player.getLocation(), radius);
        if (enemies.isEmpty() || sacrificed <= 0) {
            return 0;
        }

        final double total = skill.stat(player, SkillStat.DAMAGE, sacrificed * damageShare);
        final double each = total / enemies.size();
        for (LivingEntity enemy : enemies) {
            final DamageEvent event = new DamageEvent(enemy, player, null,
                    new SkillDamageCause(skill).withCategory(MAGIC), each, "Blood Pact");
            damage.processDamageEvent(event);
            Particle.DAMAGE_INDICATOR.builder()
                    .location(enemy.getLocation().add(0, enemy.getHeight() / 2, 0))
                    .offset(0.3, 0.4, 0.3)
                    .count(6)
                    .receivers(48)
                    .spawn();
        }
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 2.0f, 0.6f);
        return each;
    }
}
