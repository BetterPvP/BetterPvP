package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.CombatConfig;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.WeakHashMap;

@Singleton
@BPvPListener
public class Farshot extends Skill implements PassiveSkill, DamageSkill, OffensiveSkill {

    private final WeakHashMap<Projectile, Location> projectiles = new WeakHashMap<>();

    private double baseMaxDamage;
    private double maxDamageIncreasePerLevel;
    private double minDamage;
    private double maxDistance;
    private double deathMessageThreshold;

    private final TypedConfig<CombatConfig> combatConfig;

    @Inject
    Farshot(Champions champions, ChampionsManager championsManager, TypedConfig<CombatConfig> combatConfig) {
        this.combatConfig = combatConfig;
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Farshot";
    }

    @Override
    public Component[] getDescription(int level) {
        Component minDamage = getValueComponent(this::getMinDamage, level);
        Component maxDamage = getValueComponent(this::getMaxDamage, level);
        Component maxDistance = getValueComponent(this::getMaxDistance, level);
        return Translations.componentLines("champions.skill.ranger.farshot.description", minDamage, maxDamage, maxDistance);
    }

    public double getMaxDamage(int level) {
        return baseMaxDamage + ((level - 1) * maxDamageIncreasePerLevel);
    }

    public double getMinDamage(int level) {
        return minDamage;
    }

    public double getMaxDistance(int level){
        return maxDistance;
    }

    private boolean isValidProjectile(Projectile projectile) {
        return projectile instanceof Arrow || projectile instanceof Trident;
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @UpdateEvent(delay = 200)
    public void update() {
        Iterator<Projectile> it = projectiles.keySet().iterator();
        while (it.hasNext()) {
            Projectile next = it.next();
            if (next == null) {
                it.remove();
            } else if (next.isDead()) {
                it.remove();
            } else {
                Location location = next.getLocation().add(new Vector(0, 0.25, 0));
                Particle.FIREWORK.builder().location(location).receivers(60).speed(0).spawn();
            }
        }
    }

    @EventHandler
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!(event.getProjectile() instanceof Arrow arrow)) return;

        int level = getLevel(player);
        if (level > 0) {
            PlayerCanUseSkillEvent skillEvent = UtilServer.callEvent(new PlayerCanUseSkillEvent(player, this));
            if (!skillEvent.isCancelled()) {
                projectiles.put(arrow, arrow.getLocation());
            }
        }
    }

    public static double horizontalOffset(Location loc1, Location loc2) {
        double deltaX = loc1.getX() - loc2.getX();
        double deltaZ = loc1.getZ() - loc2.getZ();
        return Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(DamageEvent event) {
        if (!(event.getProjectile() instanceof Projectile projectile)) return;
        if (!(event.getDamager() instanceof Player damager)) return;
        if (!isValidProjectile(projectile)) return;
        if (!projectiles.containsKey(projectile)) return;

        Location loc = projectiles.remove(projectile);
        int level = getLevel(damager);
        double distance = UtilMath.offset(loc, event.getDamagee().getLocation());
        double maxDamage = getMaxDamage(level);

        double distanceFactor = Math.min(distance / maxDistance, 1.0);
        double damageMultiplier = Math.pow(distanceFactor, 2);
        double scaledDamage = minDamage + (damageMultiplier * (maxDamage));

        if (scaledDamage > combatConfig.get().getArrowBaseDamage()){
            UtilMessage.message(damager, getClassType().getDisplayName(), "champions.skill.ranger.farshot.damage", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.format("%.1f", scaledDamage), NamedTextColor.YELLOW));
        }

        event.getDamagee().getWorld().playSound(event.getDamagee().getLocation(), Sound.ENTITY_BREEZE_JUMP, (float)(2.0F * damageMultiplier), 1.5f);

        event.setDamage(scaledDamage);
        event.addReason(getName() + (distance > deathMessageThreshold ? " (" + (int) distance + " blocks)" : ""));
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getEntity() instanceof Projectile projectile) {
            if (event.getHitBlock() != null || event.getHitEntity() == null) {
                projectiles.entrySet().removeIf(entry -> entry.getKey().equals(projectile));
            }
        }
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        baseMaxDamage = getConfig("baseMaxDamage", 11.0, Double.class);
        maxDamageIncreasePerLevel = getConfig("maxDamageIncreasePerLevel", 2.0, Double.class);
        minDamage = getConfig("minDamage", 2.0, Double.class);
        maxDistance = getConfig("maxDistance", 40.0, Double.class);
        deathMessageThreshold = getConfig("deathMessageThreshold", 24.0, Double.class);
    }
}