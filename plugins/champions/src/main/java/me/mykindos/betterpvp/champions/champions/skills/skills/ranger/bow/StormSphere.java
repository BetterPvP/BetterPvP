package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.AreaOfEffectSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DebuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareArrowSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.location.Geometry;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;


@Singleton
public class StormSphere extends PrepareArrowSkill implements AreaOfEffectSkill, DebuffSkill, OffensiveSkill {

    private final WeakHashMap<Player, StormData> activeSpheres = new WeakHashMap<>();
    private double radius;
    private double duration;
    private double increaseDurationPerLevel;
    private double radiusIncreasePerLevel;
    private double burstDuration;

    @Inject
    StormSphere(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Storm Sphere";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component burstDuration = getValueComponent(this::getBurstDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component silences = Translations.component("champions.skill.effect.silences.name").color(NamedTextColor.WHITE);
        Component shocks = Translations.component("champions.skill.effect.shocks.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.storm-sphere.description", radius, duration, burstDuration, cooldown, silences, shocks);
    }

    public double getRadius(int level) {
        return radius + (level - 1) * radiusIncreasePerLevel;
    }

    public double getDuration(int level) {
        return duration + (level - 1) * increaseDurationPerLevel;
    }
    public double getBurstDuration(int level){
        return burstDuration;
    }


    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {

        return SkillType.BOW;
    }

    @Override
    public boolean canUse(Player player) {
        boolean use = super.canUse(player);
        if (championsManager.getEffects().hasEffect(player, EffectTypes.PROTECTION)) {
            UtilMessage.message(player, "core.prefix.protection", "champions.skill.protection");
            return false;
        }
        return use;
    }

    @Override
    public boolean activate(Player player, int level) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2.5F, 2.0F);
        active.add(player.getUniqueId());
        return true;
    }

    @UpdateEvent(delay = 100)
    public void onUpdate() {
        Iterator<Map.Entry<Player, StormData>> it = activeSpheres.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Player, StormData> entry = it.next();
            Player player = entry.getKey();

            if (player == null || !player.isOnline()) {
                it.remove();
                continue;
            }

            int level = getLevel(player);

            if (level <= 0) {
                it.remove();
                continue;
            }

            if (UtilTime.elapsed(entry.getValue().getTimestamp(), (long) stat(player, SkillStat.DURATION, getDuration(level)) * 1000L)) {
                it.remove();
                continue;
            }

            final double sphereRadius = stat(player, SkillStat.RADIUS, getRadius(level));
            Location location = entry.getValue().getLocation();
            //Spawn particles every second and silence in bursts
            if (UtilTime.elapsed(entry.getValue().getLastParticleSpawn(), 1000L)) {
                entry.getValue().setLastParticleSpawn(System.currentTimeMillis());

                for (Location point : Geometry.getSphere(entry.getValue().getLocation(), sphereRadius, 25)) {
                    spawnParticles(player, point);
                }
                for (LivingEntity target : UtilEntity.getNearbyEnemies(player, location, sphereRadius)) {
                    if (target.hasLineOfSight(location)){
                        if (!championsManager.getEffects().hasEffect(target, EffectTypes.PROTECTION)) {
                            championsManager.getEffects().addEffect(target, player, EffectTypes.SHOCK, (long) burstDuration * (1000L / 10L));
                            championsManager.getEffects().addEffect(target, player, EffectTypes.SILENCE, (long) burstDuration * 1000L);
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onArrowHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow)) return;
        if (!(arrow.getShooter() instanceof Player player)) return;
        if (!arrows.contains(arrow)) return;
        if (!hasSkill(player)) return;

        final double sphereRadius = stat(player, SkillStat.RADIUS, getRadius(getLevel(player)));
        for (Location point : Geometry.getSphere(arrow.getLocation(), sphereRadius, 25)) {
            spawnParticles(player, point);
        }

        player.getWorld().playSound(arrow.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_AMBIENT_LAND, 0.5F, 2.0F);

        activeSpheres.put(player, new StormData(System.currentTimeMillis(), System.currentTimeMillis(), arrow.getLocation()));

        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, arrow.getLocation(), sphereRadius)) {
            if (target.hasLineOfSight(arrow.getLocation())){
                if (!championsManager.getEffects().hasEffect(target, EffectTypes.PROTECTION)) {
                    championsManager.getEffects().addEffect(target, player, EffectTypes.SHOCK, (long) burstDuration * (1000L / 10L));
                    championsManager.getEffects().addEffect(target, player, EffectTypes.SILENCE, (long) burstDuration * 1000L);
                }
            }
        }
    }

    private void spawnParticles(Player player, Location point) {
        final Color color = UtilMath.randDouble(0.0, 1.0) > 0.5 ? Color.TEAL : Color.BLUE;
        final Color toColor = UtilMath.randDouble(0.0, 1.0) > 0.5 ? Color.BLUE : Color.AQUA;
        new ParticleBuilder(Particle.DUST_COLOR_TRANSITION)
                .location(point)
                .count(1)
                .speed(1)
                .data(new Particle.DustTransition(color, toColor, 1.5f))
                .source(player)
                .receivers(60)
                .spawn();
    }

    @Override
    public void onHit(Player damager, LivingEntity target, int level) {
        LightningStrike lightning = target.getWorld().strikeLightning(target.getLocation());
        lightning.setMetadata("StormSphere", new FixedMetadataValue(champions, true));
    }

    @EventHandler
    public void onEntityCombustByEntity(EntityCombustByEntityEvent event) {
        if (event.getCombuster() instanceof LightningStrike lightning) {
            if (lightning.hasMetadata("StormSphere")) {
                event.setCancelled(true);
            }
        }
    }

    @Override
    public void displayTrail(Location location) {
        new ParticleBuilder(Particle.DRIPPING_WATER)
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
    public void loadSkillConfig(){
        radius = getConfig("radius", 5.0, Double.class);
        duration = getConfig("duration", 4.0, Double.class);
        increaseDurationPerLevel = getConfig("increaseDurationPerLevel", 0.5, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        burstDuration = getConfig("burstDuration", 1.0, Double.class);
    }

    @AllArgsConstructor
    @Getter
    @Setter
    private class StormData {
        private final long timestamp;
        private long lastParticleSpawn;
        private final Location location;
    }
}
