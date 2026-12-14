package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.BlockShapes;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Seismic Slam, on right click with an axe: the brute leaps up, dives forward three quarters of a second later, and
 * on landing knocks back and damages the enemies around them, more the closer they are and the further the brute
 * fell.
 * <p>
 * The listener skill kept the leap's delayed task and the dive in two maps, ticked by an updater and dropped on
 * death. Here the slam is kept in the actor scope (also dropped on death and quit) and a background interaction on
 * the tick input dives once the leap's 15 ticks are up and slams on landing. Radius and damage go through the stat
 * lookup.
 */
@Singleton
public class SeismicSlamInteraction extends SkillInteraction<SeismicSlam> {

    /** The slam in progress. */
    static final ActorKey<Slam> SLAM = ActorKey.of("seismic_slam:slam");

    /** Ticks from the leap to the dive. */
    static final int LEAP_TICKS = 15;

    /** A slam in progress: the leap, then the dive from {@link #maxY}. */
    static final class Slam {
        int ticks;
        boolean diving;
        int maxY;
    }

    private final EffectManager effects;
    private final ActorStateStore state;
    private final DamageEventProcessor damageEventProcessor;
    private final List<SkillInteraction<SeismicSlam>> background;

    @Inject
    SeismicSlamInteraction(SeismicSlam skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                           ActorStateStore state, DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.effects = effects;
        this.state = state;
        this.damageEventProcessor = damageEventProcessor;
        this.background = List.of(new Land());
    }

    @Override
    public @NotNull List<SkillInteraction<SeismicSlam>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        VelocityData velocityData = new VelocityData(new Vector(0, 1.3, 0), 1, false, 0, 1.0, 1, true);
        UtilVelocity.velocity(player, null, velocityData, VelocityType.CUSTOM);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 0.5f);
        Particle.CLOUD.builder()
                .count(20)
                .location(player.getLocation().clone().add(0.0, 0.1, 0.0))
                .receivers(60)
                .speed(0.078)
                .spawn();

        state.set(player.getUniqueId(), SLAM, new Slam());
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * One tick of a slam in progress: the dive once the leap is up, then the slam on landing.
     */
    void update(Player player, int level) {
        final Slam slam = state.get(player.getUniqueId(), SLAM).orElse(null);
        if (slam == null) {
            return;
        }
        if (!player.isValid() || player.getGameMode() == GameMode.SPECTATOR) {
            state.remove(player.getUniqueId(), SLAM);
            return;
        }

        if (!slam.diving) {
            if (++slam.ticks >= LEAP_TICKS) {
                dive(player, slam);
            }
            return;
        }

        final boolean grounded = Footing.isGrounded(player)
                || player.getLocation().getBlock().getRelative(BlockFace.DOWN).getType().isSolid();
        if (grounded) {
            state.remove(player.getUniqueId(), SLAM);
            slam(player, level, slam.maxY);
        }
    }

    private void dive(Player player, Slam slam) {
        slam.diving = true;
        slam.maxY = player.getLocation().getBlockY();
        player.setVelocity(player.getLocation().getDirection().multiply(1.3).add(new Vector(0, -0.5, 0)));
        effects.addEffect(player, player, EffectTypes.NO_FALL, skill.getName(), 9999, 100, true, true, Footing::isGrounded);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 0.7f);
    }

    /** The landing: knocks back and damages the enemies around the brute. */
    void slam(Player player, int level, int maxY) {
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        int hits = 0;
        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, player.getLocation(), radius)) {
            if (target.equals(player)) {
                continue;
            }

            if (target.getLocation().getY() - player.getLocation().getY() >= 3) {
                continue;
            }
            double percentageMultiplier = 1 - (UtilMath.offset(player, target) / radius);

            double scaledVelocity = 0.6 + percentageMultiplier * 0.4;
            Vector trajectory = UtilVelocity.getTrajectory2d(player.getLocation().toVector(), target.getLocation().toVector());
            VelocityData velocityData = new VelocityData(trajectory, scaledVelocity, true, 0, 0.2 + percentageMultiplier / 1.2, 1, true);
            UtilVelocity.velocity(target, player, velocityData);

            hits++;
            double damage = calculateDamage(player, level, target, maxY);
            damageEventProcessor.processDamageEvent(new DamageEvent(target, player, null, new SkillDamageCause(skill),
                    damage, skill.getName()));
            if (target instanceof Player damagee) {
                UtilMessage.message(damagee, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                        Component.text(player.getName(), NamedTextColor.YELLOW),
                        skill.getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
            }
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.4f, 0.2f);
        for (Block cur : BlockShapes.getInRadius(player.getLocation(), 4d).keySet()) {
            if (BlockKinds.airFoliage(cur.getRelative(BlockFace.UP)) && !BlockKinds.airFoliage(cur)) {
                cur.getWorld().playEffect(cur.getLocation(), Effect.DESTROY_BLOCK, cur.getType().createBlockData());
            }
        }
        slammed(player, level, hits);
    }

    /**
     * After a landing, for an override that acts on it (Aftershock). Does nothing by default.
     *
     * @param hits how many enemies the landing hit
     */
    protected void slammed(Player player, int level, int hits) {
    }

    /**
     * @return what the fall bonus, per ten blocks and its cap, is multiplied by: 1 by default
     */
    protected double fallBonusMultiplier() {
        return 1;
    }

    /**
     * @return the slam's damage to {@code target}: a quarter of the skill's damage at the edge of the radius, up to
     * all of it plus the fall bonus at the centre
     */
    double calculateDamage(Player player, int level, LivingEntity target, int maxY) {
        final double fullDamage = skill.stat(player, SkillStat.DAMAGE, skill.getSlamDamage(level));
        double minDamage = fullDamage / 4;
        double maxDistance = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));

        double distance = player.getLocation().distance(target.getLocation());
        double distanceFactor = 1 - (distance / maxDistance);
        distanceFactor = Math.max(0, Math.min(distanceFactor, 1));

        final double fallBonus = fallBonusMultiplier();
        double verticalDistanceBonus = Math.min(8 * fallBonus, (Math.abs(maxY - target.getLocation().getY()) / 10)
                * skill.getBonusDamagePerTenBlocks(level) * fallBonus);

        return minDamage + (verticalDistanceBonus + (fullDamage - minDamage)) * distanceFactor;
    }

    /** Dives once the leap is up, and slams on landing, whatever the brute holds. */
    private final class Land extends SkillInteraction<SeismicSlam> {

        private Land() {
            super(SeismicSlamInteraction.this.skill, InteractionInputs.TICK, SeismicSlamInteraction.this.levels,
                    SeismicSlamInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            update(player, level);
            return InteractionResult.Success.ADVANCE;
        }
    }
}
