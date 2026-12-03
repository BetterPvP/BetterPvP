package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.AreaOfEffectSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CrowdControlSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareArrowSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

@Singleton
public class ExplosiveArrow extends PrepareArrowSkill implements DamageSkill, OffensiveSkill, AreaOfEffectSkill, CrowdControlSkill {

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double radiusIncreasePerLevel;
    private double radius;
    private double velocityMultiplier;
    private boolean groundBoost;
    private double yMax;
    private double yAdd;
    private final Map<UUID, Arrow> explosiveArrows = new HashMap<>();
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    ExplosiveArrow(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Explosive Arrow";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.ranger.explosive-arrow.description", damage, radius, cooldown);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getRadius(int level) {
        return radius + ((level - 1) * radiusIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.BOW;
    }

    private void doExplosion(Player player, Location arrowLocation, int level) {
        List<LivingEntity> enemies = UtilEntity.getNearbyEnemies(player, arrowLocation, stat(player, SkillStat.RADIUS, getRadius(level)));
        Location explosionCenter = arrowLocation.clone().add(0, -2, 0);

        for (LivingEntity enemy : enemies) {
            Vector direction = enemy.getLocation().toVector().subtract(explosionCenter.toVector()).normalize();
            VelocityData velocityData = new VelocityData(direction, velocityMultiplier, false, 0.0D, yAdd, yMax, groundBoost);
            UtilVelocity.velocity(enemy, player, velocityData, VelocityType.CUSTOM);
            damageEventProcessor.processDamageEvent(new DamageEvent(enemy,
                    player,
                    null,
                    new SkillDamageCause(this).withBukkitCause(PROJECTILE),
                    stat(player, SkillStat.DAMAGE, getDamage(level)),
                    "Explosive Arrow"));
        }

        if (arrowLocation.distance(player.getLocation()) <= stat(player, SkillStat.RADIUS, getRadius(level))) {
            Vector direction = player.getLocation().toVector().subtract(explosionCenter.toVector()).normalize();
            VelocityData velocityData = new VelocityData(direction, velocityMultiplier, false, 0.0D, yAdd, yMax, groundBoost);
            UtilVelocity.velocity(player, player, velocityData, VelocityType.CUSTOM);
        }

        Particle.EXPLOSION_EMITTER.builder()
                .location(arrowLocation)
                .receivers(60)
                .spawn();
    }

    @Override
    public boolean activate(Player player, int level) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2.5F, 2.0F);
        active.add(player.getUniqueId());
        return true;
    }

    @Override
    public void onHit(Player damager, LivingEntity target, int level) {
        //ignore
    }

    @Override
    public void processEntityShootBowEvent(EntityShootBowEvent event, Player player, int level, Arrow arrow) {
        explosiveArrows.put(player.getUniqueId(), arrow);
    }

    @EventHandler
    public void onArrowHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow)) return;
        if (!(arrow.getShooter() instanceof Player player)) return;
        if (!hasSkill(player)) return;
        if (!explosiveArrows.containsValue(arrow)) return;

        int level = getLevel(player);
        Location arrowLocation = arrow.getLocation();

        explosiveArrows.remove(player.getUniqueId());
        player.getWorld().playSound(arrowLocation, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 1.0F);
        UtilServer.runTaskLater(champions, () -> doExplosion(player, arrowLocation, level), 1);
        //delay required or else doesnt work
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        explosiveArrows.remove(playerId);
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        UUID playerId = event.getEntity().getUniqueId();
        explosiveArrows.remove(playerId);
    }

    @UpdateEvent
    public void updateArrowTrail() {
        Iterator<Arrow> iterator = explosiveArrows.values().iterator();
        while (iterator.hasNext()) {
            Arrow arrow = iterator.next();
            if (arrow.isDead() || !arrow.isValid()) {
                iterator.remove();
            } else {
                displayTrail(arrow.getLocation());
            }
        }
    }

    @Override
    public void displayTrail(Location location) {
        new ParticleBuilder(Particle.POOF)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }

    @Override
    public Action[] getActions() {
        return SkillActions.LEFT_CLICK;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 3.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        velocityMultiplier = getConfig("velocityMultiplier", 1.2, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        radius = getConfig("radius", 4.0, Double.class);
        groundBoost = getConfig("groundBoost", true, Boolean.class);
        yAdd = getConfig("yAdd", 0.8, Double.class);
        yMax = getConfig("yMax", 0.8, Double.class);
    }
}