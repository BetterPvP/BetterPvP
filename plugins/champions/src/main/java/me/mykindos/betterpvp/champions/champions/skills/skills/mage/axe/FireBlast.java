package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;


import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CrowdControlSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.FireSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.RANGED;
import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.FIRE;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.AREA})
public class FireBlast extends Skill implements InteractSkill, CooldownSkill, Listener, FireSkill, CrowdControlSkill, OffensiveSkill {

    private double speed;
    public final Set<LargeFireball> fireballs = Collections.newSetFromMap(new WeakHashMap<>());;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseFireDuration;
    private double fireDurationIncreasePerLevel;
    private double radius;
    private double radiusIncreasePerLevel;
    private double velocityMultiplier;
    private double yAdd;
    private double yMax;
    private boolean groundBoost;
    private double fallDamageLimit;


    private final DamageEventProcessor damageEventProcessor;

    @Inject
    FireBlast(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Fire Blast";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component fireDuration = getValueComponent(SkillStat.DURATION, this::getFireDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.mage.fire-blast.description", radius, damage, fireDuration, cooldown);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getFireDuration(int level) {
        return baseFireDuration + ((level - 1) * fireDurationIncreasePerLevel);
    }

    public double getRadius(int level) {
        return radius + ((level - 1) * radiusIncreasePerLevel);

    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @UpdateEvent
    public void update() {
        Iterator<LargeFireball> it = fireballs.iterator();
        while (it.hasNext()) {
            LargeFireball fireball = it.next();
            if (fireball == null || fireball.isDead()) {
                it.remove();
                continue;
            }
            if (fireball.getLocation().getY() < 255 || !fireball.isDead()) {
                Particle.LAVA.builder().location(fireball.getLocation()).receivers(30).count(1).spawn();
            } else {
                it.remove();
            }
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getEntity() instanceof LargeFireball largeFireball) {
            fireballs.remove(largeFireball);

            if (!(largeFireball.getShooter() instanceof Player shooter)) {
                return;
            }

            int level = getLevel(shooter);
            if (level < 1) {
                return;
            }

            UtilServer.runTaskLater(champions, () -> {
                doExplosion(shooter, largeFireball.getLocation().add(0, 1, 0), level);
            }, 1L);

        }
    }

    private void doExplosion(Player shooter, Location fireballLocation, int level) {
        final List<KeyValue<LivingEntity, EntityProperty>> nearby = UtilEntity.getNearbyEntities(shooter, fireballLocation, stat(shooter, SkillStat.RADIUS, getRadius(level)), EntityProperty.ALL);

        new ParticleBuilder(Particle.EXPLOSION)
                .location(fireballLocation)
                .count(1)
                .receivers(60)
                .spawn();

        double radius = stat(shooter, SkillStat.RADIUS, getRadius(level));

        if (shooter.getLocation().getWorld().equals(fireballLocation.getWorld()) &&
                shooter.getLocation().distance(fireballLocation) <= radius &&
                nearby.stream().noneMatch(entry -> entry.get().equals(shooter))) {
            nearby.add(new KeyValue<>(shooter, EntityProperty.FRIENDLY));
        }

        for (KeyValue<LivingEntity, EntityProperty> entry : nearby) {
            EntityProperty property = entry.getValue();
            final LivingEntity target = entry.get();
            if(target.hasLineOfSight(fireballLocation)) {
                Vector fireballVector = fireballLocation.toVector();
                Vector adjustedFireballVector = fireballVector.clone().add(new Vector(0, -2, 0));
                Vector direction = target.getLocation().toVector().subtract(adjustedFireballVector).normalize();

                VelocityData velocityData = new VelocityData(direction, velocityMultiplier, false, 0.0D, yAdd, yMax, groundBoost);
                UtilVelocity.velocity(target, shooter, velocityData, VelocityType.CUSTOM);

                double fireDuration = stat(shooter, SkillStat.DURATION, getFireDuration(level));
                if (property != EntityProperty.FRIENDLY) {

                    damageEventProcessor.processDamageEvent(new DamageEvent(target,
                            shooter,
                            null,
                            new SkillDamageCause(this).withCategory(RANGED).withBukkitCause(FIRE),
                            stat(shooter, SkillStat.DAMAGE, getDamage(level)),
                            "Fire Blast"));
                    UtilServer.runTaskLater(champions, () -> UtilEntity.setFire(target, shooter, (long) (1000L * fireDuration)), 2);

                }
                if (property == EntityProperty.FRIENDLY || target.equals(shooter)) {
                    UtilServer.runTaskLater(champions, () -> {
                        championsManager.getEffects().addEffect(target, shooter, EffectTypes.NO_FALL, getName(), (int) fallDamageLimit,
                                50L, true, true, Footing::isGrounded);
                    }, 3L);
                }
            }
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        if (event.getEntity() instanceof LargeFireball largeFireball) {
            fireballs.remove(largeFireball);
            largeFireball.getWorld().playSound(largeFireball.getLocation(), Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 2.0f, 1.0f);
        }
    }

    @EventHandler
    public void onDamage(DamageEvent event) {
        if (event.getProjectile() != null) {
            Projectile fireball = event.getProjectile();
            if (fireball instanceof LargeFireball && fireball.getShooter() instanceof Player) {
                event.setCancelled(true);
            }
        }
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public boolean activate(Player player, int level) {
        LargeFireball fireball = player.launchProjectile(LargeFireball.class, player.getLocation().getDirection().multiply(speed));
        fireball.setYield(0);
        fireball.setIsIncendiary(false);

        fireballs.add(fireball);
        fireball.getWorld().playSound(fireball.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.0f, 1.5f);
        return true;

    }

    @Override
    public void loadSkillConfig() {
        fallDamageLimit = getConfig("fallDamageLimit", 8.0, Double.class);
        speed = getConfig("speed", 0.3, Double.class);
        baseDamage = getConfig("baseDamage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        baseFireDuration = getConfig("baseFireDuration", 1.0, Double.class);
        fireDurationIncreasePerLevel = getConfig("fireDurationIncreasePerLevel", 0.4, Double.class);
        radius = getConfig("radius", 4.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        velocityMultiplier = getConfig("velocityMultiplier", 2.0, Double.class);
        yAdd = getConfig("yAdd", 0.4, Double.class);
        yMax = getConfig("yMax", 0.8, Double.class);
        groundBoost = getConfig("groundBoost", true, Boolean.class);

    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }
}