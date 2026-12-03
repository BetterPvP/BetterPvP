package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.data.SeismicSlamData;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CrowdControlSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.MovementSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.BlockShapes;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.AREA)
public class SeismicSlam extends Skill implements InteractSkill, CooldownSkill, Listener, OffensiveSkill, MovementSkill, CrowdControlSkill, DamageSkill {

    private final Map<Player, SeismicSlamData> slams = new WeakHashMap<>();
    private final Map<Player, BukkitTask> jumps = new WeakHashMap<>();
    private final DamageEventProcessor damageEventProcessor;

    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double bonusDamagePerTenBlocks;

    @Inject
    SeismicSlam(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }


    @Override
    public String getName() {
        return "Seismic Slam";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getSlamDamage, level);
        Component bonusDamage = getValueComponent(this::getBonusDamagePerTenBlocks, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.brute.seismic-slam.description",
                radius,
                damage,
                bonusDamage,
                cooldown
        );
    }

    public double getSlamDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getBonusDamagePerTenBlocks(int level) {
        return bonusDamagePerTenBlocks;
    }

    public double getRadius(int level) {
        return baseRadius + (radiusIncreasePerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        slams.remove(event.getPlayer());
        final BukkitTask jump = jumps.remove(event.getEntity());
        if (jump != null) jump.cancel();
    }

    @UpdateEvent
    public void onUpdate() {
        // Existing slam logic
        Iterator<Map.Entry<Player, SeismicSlamData>> slamIterator = slams.entrySet().iterator();
        while (slamIterator.hasNext()) {
            Map.Entry<Player, SeismicSlamData> entry = slamIterator.next();
            Player player = entry.getKey();

            if (player != null && player.isValid() && player.getGameMode() != GameMode.SPECTATOR) {
                boolean isPlayerGrounded = Footing.isGrounded(player) || player.getLocation().getBlock().getRelative(BlockFace.DOWN).getType().isSolid();;

                if (isPlayerGrounded) {
                    slam(player, entry.getValue());
                    slamIterator.remove();
                }
            } else {
                slamIterator.remove();
            }
        }

        jumps.entrySet().removeIf(entry -> {
            if (entry.getKey() == null || !entry.getKey().isValid()) {
                entry.getValue().cancel();
                return true;
            }

            return false;
        });
    }


    public void slam(final Player player, SeismicSlamData data) {

        int level = getLevel(player);
        List<LivingEntity> targets = UtilEntity.getNearbyEnemies(player, player.getLocation(), stat(player, SkillStat.RADIUS, getRadius(level)));

        for (LivingEntity target : targets) {
            if (target.equals(player)) {
                continue;
            }

            if (target.getLocation().getY() - player.getLocation().getY() >= 3) {
                continue;
            }
            double percentageMultiplier = 1 - (UtilMath.offset(player, target) / stat(player, SkillStat.RADIUS, getRadius(level)));

            double scaledVelocity = 0.6 + percentageMultiplier * 0.4;
            Vector trajectory = UtilVelocity.getTrajectory2d(player.getLocation().toVector(), target.getLocation().toVector());
            VelocityData velocityData = new VelocityData(trajectory, scaledVelocity, true, 0, 0.2 + percentageMultiplier / 1.2, 1, true);
            UtilVelocity.velocity(target, player, velocityData);

            double damage = calculateDamage(player, target, data);
            damageEventProcessor.processDamageEvent(new DamageEvent(target, player, null, new SkillDamageCause(this),
                    damage, getName()));
            if (target instanceof Player damagee) {
                UtilMessage.message(damagee, getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(player.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
            }
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.4f, 0.2f);
        for (Block cur : BlockShapes.getInRadius(player.getLocation(), 4d).keySet()) {
            if (BlockKinds.airFoliage(cur.getRelative(BlockFace.UP)) && !BlockKinds.airFoliage(cur)) {
                cur.getWorld().playEffect(cur.getLocation(), Effect.DESTROY_BLOCK, cur.getType().createBlockData());
            }
        }
    }

    public double calculateDamage(Player player, LivingEntity target, SeismicSlamData data) {
        int level = getLevel(player);
        double minDamage = stat(player, SkillStat.DAMAGE, getSlamDamage(level)) / 4;
        double maxDistance = stat(player, SkillStat.RADIUS, getRadius(level));

        double distance = player.getLocation().distance(target.getLocation());
        double distanceFactor = 1 - (distance / maxDistance);
        distanceFactor = Math.max(0, Math.min(distanceFactor, 1));

        double verticalDistanceBonus = Math.min(8, (Math.abs(data.getMaxY() - target.getLocation().getY()) / 10) * bonusDamagePerTenBlocks);

        return minDamage + (verticalDistanceBonus + (stat(player, SkillStat.DAMAGE, getSlamDamage(level)) - minDamage)) * distanceFactor;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public boolean activate(Player player, int level) {
        Vector vec = new Vector(0, 1.3, 0);
        VelocityData velocityData = new VelocityData(vec, 1, false, 0, 1.0, 1, true);
        UtilVelocity.velocity(player, null, velocityData, VelocityType.CUSTOM);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 0.5f);
        Particle.CLOUD.builder()
                .count(20)
                .location(player.getLocation().clone().add(0.0, 0.1, 0.0))
                .receivers(60)
                .speed(0.078)
                .spawn();

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                jumps.remove(player);
                slams.put(player, new SeismicSlamData(player.getLocation().getBlockY()));

                player.setVelocity(player.getLocation().getDirection().multiply(1.3).add(new Vector(0, -0.5, 0)));
                championsManager.getEffects().addEffect(player, player, EffectTypes.NO_FALL, "Seismic Slam", 9999, 100, true, true, Footing::isGrounded);
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 0.7f);
            }
        }.runTaskLater(champions, 15);
        jumps.put(player, task);
        return true;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public void loadSkillConfig() {
        baseRadius = getConfig("baseRadius", 5.5, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.5, Double.class);
        baseDamage = getConfig("baseDamage", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        bonusDamagePerTenBlocks = getConfig("bonusDamagePerTenBlocks", 1.0, Double.class);
    }
}
