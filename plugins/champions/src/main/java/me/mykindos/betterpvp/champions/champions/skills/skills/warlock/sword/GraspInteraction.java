package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.framework.customtypes.CustomArmourStand;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.RANGED;

/**
 * Grasp, on right click with a sword: a wave of skulls runs from where the warlock looks back to them, hurting the
 * enemies it passes and dragging them in front of the warlock. The listener skill's {@code canUse}, which refused a
 * target closer than 3 blocks with a message, is {@link #beforeCosts}.
 * <p>
 * Who the wave has hit is kept for the use instead of in a map per player, and each skull is removed 200 ms after it
 * appears by a scheduled task instead of the skill's tick loop, so this needs no handler of its own. The reach goes
 * through {@link SkillStat#RANGE} and the damage through {@link SkillStat#DAMAGE}.
 */
@Singleton
public class GraspInteraction extends SkillInteraction<Grasp> {

    /** How long each skull stays, in ticks: the 200 ms the skill gave it. */
    private static final long SKULL_TICKS = 4L;

    private final Champions champions;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    GraspInteraction(Grasp skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                     DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.damageEventProcessor = damageEventProcessor;
    }

    private int distance(@NotNull Player player, int level) {
        return (int) skill.stat(player, SkillStat.RANGE, skill.getDistance(level));
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        Block block = player.getTargetBlock(null, distance(player, level));
        if (block.getLocation().distance(player.getLocation()) < 3) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.warlock.grasp.too-close", skill.getDisplayName().color(NamedTextColor.GREEN));
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        return null;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        Block block = player.getTargetBlock(null, distance(player, level));
        Location startPos = player.getLocation();

        final Vector v = player.getLocation().toVector().subtract(block.getLocation().toVector()).normalize().multiply(skill.getSpeed(level));
        v.setY(0);

        final Location loc = block.getLocation().add(v);
        final Set<LivingEntity> hit = new HashSet<>();
        final double damage = skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level));

        final BukkitTask runnable = new BukkitRunnable() {

            @Override
            public void run() {

                boolean skip = false;
                if ((loc.getBlock().getType() != Material.AIR)
                        && BlockKinds.solid(loc.getBlock())) {

                    loc.add(0.0D, 1.0D, 0.0D);
                    if ((loc.getBlock().getType() != Material.AIR)
                            && BlockKinds.solid(loc.getBlock())) {
                        skip = true;
                    }
                }

                Location compare = loc.clone();
                compare.setY(startPos.getY());
                if (compare.distance(startPos) < 1) {
                    cancel();
                    return;
                }

                if ((loc.clone().add(0.0D, -1.0D, 0.0D).getBlock().getType() == Material.AIR)) {
                    loc.add(0.0D, -1.0D, 0.0D);
                }

                for (int i = 0; i < 10; i++) {

                    loc.add(v);
                    if (!skip) {
                        Location tempLoc = new Location(player.getWorld(), loc.getX() + UtilMath.randDouble(-2D, 2.0D), loc.getY() + UtilMath.randDouble(0.0D, 0.5D) - 0.50,
                                loc.getZ() + UtilMath.randDouble(-2.0D, 2.0D));

                        createArmourStand(player, tempLoc.clone(), hit, damage);
                        createArmourStand(player, tempLoc.clone().add(0, 1, 0), hit, damage);
                        createArmourStand(player, tempLoc.clone().add(0, 2, 0), hit, damage);

                        if (i % 2 == 0) {
                            player.getWorld().playSound(tempLoc, Sound.ENTITY_VEX_DEATH, 0.3f, 0.3f);
                        }
                    }
                }
            }

        }.runTaskTimer(champions, 0, 2);

        UtilServer.runTaskLater(champions, () -> {
            runnable.cancel();
            hit.clear();
        }, 40);
        return InteractionResult.Success.ADVANCE;
    }

    private void createArmourStand(Player player, Location loc, Set<LivingEntity> hit, double damage) {
        CustomArmourStand as = new CustomArmourStand(((CraftWorld) loc.getWorld()).getHandle());
        ArmorStand stand = (ArmorStand) as.spawn(loc);
        stand.setVisible(false);
        stand.getEquipment().setHelmet(new ItemStack(Material.WITHER_SKELETON_SKULL));
        stand.setGravity(false);

        stand.setSmall(true);
        stand.setHeadPose(new EulerAngle(UtilMath.randomInt(360), UtilMath.randomInt(360), UtilMath.randomInt(360)));
        UtilServer.runTaskLater(champions, stand::remove, SKULL_TICKS);

        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, loc, 1)) {
            if (target.getLocation().distance(player.getLocation()) < 3) continue;
            Location targetLocation = player.getLocation();
            targetLocation.add(targetLocation.getDirection().normalize().multiply(2));

            if (hit.add(target)) {
                damageEventProcessor.processDamageEvent(new DamageEvent(target,
                        player,
                        null,
                        new SkillDamageCause(skill).withCategory(RANGED),
                        damage,
                        skill.getName()));
                VelocityData velocityData = new VelocityData(UtilVelocity.getTrajectory(target.getLocation(), targetLocation), 1.0, false, 0, 0.5, 1, true);
                UtilVelocity.velocity(target, player, velocityData);
            }
        }
    }
}
