package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;


@Singleton
@SkillTags({SkillTag.HEALTH, SkillTag.TEAM})
public class SoulBonds extends ActiveToggleSkill implements EnergySkill {

    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseHealCooldown;
    private double healCooldownDecreasePerLevel;
    private double baseHealSpeed;
    private double healSpeedIncreasePerLevel;
    private double baseHealMultiplier;
    private double healMultiplierIncreasePerLevel;
    private double baseHealOnHit;
    private double healOnHitIncreasePerLevel;
    private double baseReceiveMultiplier;
    private double receiveMultiplierIncreasePerLevel;

    private final HashMap<UUID, Double> healthStored = new HashMap<>();
    private final HashMap<UUID, Double> transferredHealthAccumulator = new HashMap<>();
    private final HashMap<UUID, Long> lastHealTime = new HashMap<>();
    private final HashMap<UUID, BukkitRunnable> trackingTrails = new HashMap<>();

    @Inject
    SoulBonds(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Soul Bonds";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(this::getRadius, level);
        Component healSpeed = getValueComponent(this::getHealSpeed, level);
        Component receiveMultiplier = Component.text(String.format("%.0f", getReceiveMultiplier(level) * 100), NamedTextColor.GREEN);
        Component healOnHit = getValueComponent(this::getHealOnHit, level);
        Component energyStart = getValueComponent(SkillStat.ENERGY, this::getEnergyStartCost, level);
        Component energyPerSec = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        return Translations.componentLines("champions.skill.warlock.soul-bonds.description", radius, healSpeed, receiveMultiplier, healOnHit, energyStart, energyPerSec);
    }

    public double getRadius(int level) {
        return baseRadius + ((level-1) * radiusIncreasePerLevel);
    }

    public double getHealSpeed(int level) {
        return baseHealSpeed + ((level - 1) * healSpeedIncreasePerLevel);
    }
    public double getHealMultiplier(int level) {
        return baseHealMultiplier + ((level - 1) * healMultiplierIncreasePerLevel);
    }

    public double getHealOnHit(int level) {
        return baseHealOnHit + ((level - 1) * healOnHitIncreasePerLevel);
    }

    public double getReceiveMultiplier(int level) {
        return baseReceiveMultiplier + ((level - 1) * receiveMultiplierIncreasePerLevel);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMeleeHit(DamageEvent event) {
        if (!event.isDamageeLiving()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamager() instanceof Player damager)) return;
        if (!active.contains(damager.getUniqueId())) return;

        int level = getLevel(damager);
        if (level <= 0) return;

        final LivingEntity damagee = event.getLivingDamagee();
        if (damagee == null) return;

        UtilEntity.health(damager, getHealOnHit(level));
        damager.getWorld().spawnParticle(Particle.HEART, damager.getLocation().add(0, 1.5, 0), 2, 0.3, 0.3, 0.3, 0);
    }


    public boolean process(Player player) {
        HashMap<String, Long> updateCooldowns = updaterCooldowns.get(player.getUniqueId());

        if (updateCooldowns.getOrDefault("audio", 0L) < System.currentTimeMillis()) {
            audio(player);
            updateCooldowns.put("audio", System.currentTimeMillis() + 1000);
        }

        return onUpdate(player);
    }

    @Override
    public void toggleActive(Player player) {
        if (championsManager.getEnergy().use(player, getName(), (float) stat(player, SkillStat.ENERGY, getEnergyStartCost(getLevel(player))), false)) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.warlock.soul-bonds.on", Translations.component("champions.skill.toggle.on").color(NamedTextColor.GREEN));
        }
    }

    private void audio(Player player) {
        player.getWorld().playSound(player.getLocation(), Sound.PARTICLE_SOUL_ESCAPE, 0.5F, 0.75F);
    }

    public boolean onUpdate(Player player) {

        if (player != null) {
            int level = getLevel(player);
            if (level <= 0 || !championsManager.getEnergy().use(player, getName(), getEnergy(player, level) / 20, true)
                    || championsManager.getEffects().hasEffect(player, EffectTypes.SILENCE)) {
                return false;
            } else {
                double distance = getRadius(level);
                findAndHealLowestHealthPlayer(player, level, distance);
            }
        }

        return true;
    }

    public void createParticlesForPlayers(Player caster, List<KeyValue<Player, EntityProperty>> nearbyPlayerKeyValues) {
        caster.getWorld().spawnParticle(Particle.SOUL, caster.getLocation().add(0, 1.0, 0), 1, 0.1, 0.1, 0.1, 0);

        for (KeyValue<Player, EntityProperty> keyValue : nearbyPlayerKeyValues) {
            Player player = keyValue.getKey();
            player.getWorld().spawnParticle(Particle.SOUL, player.getLocation().add(0, 1.0, 0), 1, 0.1, 0.1, 0.1, 0);
        }
    }

    private void findAndHealLowestHealthPlayer(Player caster, int level, double distance) {
        List<KeyValue<Player, EntityProperty>> nearbyPlayerKeyValues = UtilPlayer.getNearbyPlayers(caster, caster.getLocation(), distance, EntityProperty.FRIENDLY);
        createParticlesForPlayers(caster, nearbyPlayerKeyValues);

        Player highestHealthPlayer = caster;
        Player lowestHealthPlayer = caster;
        double highestHealth = caster.getHealth();
        double lowestHealth = caster.getHealth();

        for (KeyValue<Player, EntityProperty> keyValue : nearbyPlayerKeyValues) {
            Player p = keyValue.getKey();
            double health = p.getHealth();
            boolean maxHealth = health == UtilPlayer.getMaxHealth(p);

            if (health > highestHealth) {
                highestHealth = health;
                highestHealthPlayer = p;
            }
            if (!maxHealth && health < lowestHealth) {
                lowestHealth = health;
                lowestHealthPlayer = p;
            }
        }

        double healthDifference = highestHealth - lowestHealth;
        double healthToTransfer = healthDifference * getHealMultiplier(level);

        if (healthDifference >= 2 && (highestHealthPlayer.getHealth() - healthToTransfer) > 2) {
            long currentTime = System.currentTimeMillis();
            long lastHeal = lastHealTime.getOrDefault(lowestHealthPlayer.getUniqueId(), 0L);
            if (currentTime - lastHeal > (getHealSpeed(level) * 1000L)) {
                highestHealthPlayer.setHealth(highestHealthPlayer.getHealth() - healthToTransfer);
                healthStored.put(lowestHealthPlayer.getUniqueId(), healthToTransfer * getReceiveMultiplier(level));
                lastHealTime.put(lowestHealthPlayer.getUniqueId(), currentTime);
                createTrackingTrail(highestHealthPlayer, lowestHealthPlayer);
            }
        }
    }

    private void createTrackingTrail(Player source, Player target) {
        BukkitRunnable trailTask = new BukkitRunnable() {
            Location currentLocation = source.getLocation().add(0, 1.5, 0);

            @Override
            public void run() {
                if (!target.isOnline() || !healthStored.containsKey(target.getUniqueId()) || target.isDead()) {
                    trackingTrails.remove(source.getUniqueId());
                    healthStored.remove(target.getUniqueId());
                    this.cancel();
                    return;
                }

                int level = getLevel(source.getPlayer());
                Vector direction = target.getLocation().add(0, 1.5, 0).subtract(currentLocation).toVector().normalize().multiply(getHealSpeed(level));
                currentLocation.add(direction);

                source.getWorld().spawnParticle(Particle.SOUL, currentLocation, 1, 0.1, 0.1, 0.1, 0);

                if (currentLocation.distance(target.getLocation().add(0, 1.5, 0)) <= getHealSpeed(level)) {
                    double healthToAdd = healthStored.remove(target.getUniqueId());
                    target.setHealth(Math.min(target.getHealth() + healthToAdd, UtilPlayer.getMaxHealth(target)));
                    target.getWorld().spawnParticle(Particle.HEART, target.getLocation().add(0, 1.5, 0), 5, 0.5, 0.5, 0.5, 0);
                    trackingTrails.remove(source.getUniqueId());
                    this.cancel();
                }
            }
        };

        trailTask.runTaskTimer(champions, 1L, 1L);
        trackingTrails.put(source.getUniqueId(), trailTask);
    }

    @Override
    public void cancel(Player player, String reason) {
        super.cancel(player, reason);
        transferredHealthAccumulator.remove(player.getUniqueId());
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }


    @Override
    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public void loadSkillConfig() {
        baseRadius = getConfig("baseRadius", 5.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 1.0, Double.class);

        baseHealCooldown = getConfig("baseHealCooldown", 2.0, Double.class);
        healCooldownDecreasePerLevel = getConfig("healCooldownDecreasePerLevel", 0.0, Double.class);

        baseHealSpeed = getConfig("baseHealSpeed", 0.3, Double.class);
        healSpeedIncreasePerLevel = getConfig("healSpeedIncreasePerLevel", 0.0, Double.class);

        baseHealMultiplier = getConfig("baseHealMultiplier", 0.25, Double.class);
        healMultiplierIncreasePerLevel = getConfig("healMultiplierIncreasePerLevel", 0.0, Double.class);

        baseHealOnHit = getConfig("baseHealOnHit", 1.0, Double.class);
        healOnHitIncreasePerLevel = getConfig("healOnHitIncreasePerLevel", 0.5, Double.class);

        baseReceiveMultiplier = getConfig("baseReceiveMultiplier", 1.2, Double.class);
        receiveMultiplierIncreasePerLevel = getConfig("receiveMultiplierIncreasePerLevel", 0.0, Double.class);
    }
}
