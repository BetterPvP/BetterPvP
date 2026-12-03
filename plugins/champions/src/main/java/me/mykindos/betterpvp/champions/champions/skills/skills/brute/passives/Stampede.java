package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.data.StampedeData;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.MovementSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@CustomLog
@SkillTags(SkillTag.MELEE)
public class Stampede extends Skill implements PassiveSkill, MovementSkill, DamageSkill {

    private final WeakHashMap<Player, StampedeData> playerData = new WeakHashMap<>();
    private final Set<Player> trackedPlayers = Collections.newSetFromMap(new WeakHashMap<>());
    private double durationPerStack;
    private double damage;
    private int maxSpeedStrength;
    private double durationPerStackDecreasePerLevel;
    private double damageIncreasePerLevel;
    private double knockback;
    private double knockbackIncreasePerLevel;

    @Inject
    Stampede(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Stampede";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDurationPerStack, level);
        Component speed = Translations.component("champions.skill.effect.speed",
                Component.text(UtilFormat.getRomanNumeral(maxSpeedStrength))).color(NamedTextColor.WHITE);
        Component damage = getValueComponent(this::getDamage, level);
        Component knockback = getValueComponent(this::getBonusKnockback, level, 100, 0, "%");
        Component speedLabel = Translations.component("champions.skill.effect.speed.name").color(NamedTextColor.WHITE);
        return Translations.componentLines(
                "champions.skill.brute.stampede.description",
                duration,
                speed,
                damage,
                knockback,
                speedLabel
        );
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        trackedPlayers.remove(player);
        removeSpeed(player);
        playerData.remove(player);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        trackedPlayers.add(player);
    }

    public double getDamage(int level) {
        return damage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getBonusKnockback(int level) {
        return knockback + ((level - 1) * knockbackIncreasePerLevel);
    }

    public double getDurationPerStack(int level) {
        return durationPerStack - ((level - 1) * durationPerStackDecreasePerLevel);
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @UpdateEvent(delay = 200)
    public void updateSpeed() {
        for (Player player : trackedPlayers) {
            if (player != null
                    && player.isOnline()
                    && player.isSprinting()
                    && !player.hasActiveItem()
                    && !playerData.containsKey(player)
                    && getLevel(player) > 0) {
                startStampede(player);
            }
        }

        Iterator<Map.Entry<Player, StampedeData>> iterator = playerData.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Player, StampedeData> entry = iterator.next();
            Player player = entry.getKey();
            StampedeData data = entry.getValue();
            if (player == null || !player.isOnline() || !trackedPlayers.contains(player)) {
                if (player != null) {
                    removeSpeed(player);
                }
                iterator.remove();
                continue;
            }

            int level = getLevel(player);

            if (level < 1) {
                removeSpeed(player);
                iterator.remove();
                continue;
            }

            boolean isSprintingNow = player.isSprinting() && !player.isInWater() && !player.hasActiveItem();

            if (data == null) {
                data = new StampedeData(System.currentTimeMillis(), 0);
                playerData.put(player, data);
            } else if (isSprintingNow && !player.isSneaking() && !Footing.isInLiquid(player)) {
                if (UtilTime.elapsed(data.getSprintTime(), (long) ((getDurationPerStack(level)) * 1000L))) {
                    if (data.getSprintStrength() < maxSpeedStrength) {
                        data.setSprintTime(System.currentTimeMillis());
                        data.setSprintStrength(data.getSprintStrength() + 1);

                        championsManager.getEffects().addEffect(player, player, EffectTypes.SPEED, getName(), data.getSprintStrength(), 2200, true);
                        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_AMBIENT, 2.0F, 0.2F * data.getSprintStrength() + 1.2F);
                        UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.brute.stampede.level", Component.text(String.valueOf(data.getSprintStrength()), NamedTextColor.YELLOW));
                        spawnParticles(player.getLocation(), (maxSpeedStrength + 2 + 3) * 2);
                    }
                }
                if (data.getSprintStrength() > 0) {
                    championsManager.getEffects().addEffect(player, player, EffectTypes.SPEED, getName(), data.getSprintStrength(), 2200, true);
                    spawnParticles(player.getLocation(), (data.getSprintStrength() + 3) * 2);
                }
            } else {
                removeSpeed(player);
                iterator.remove();
            }
        }

    }

    private void spawnParticles(Location location, int count) {
        for (int i = 0; i < count; i ++) {
            Particle.ENTITY_EFFECT.builder()
                    .location(location.clone()
                            .add(UtilMath.randDouble(-0.2, 0.2), UtilMath.randDouble(0.0, 0.1), UtilMath.randDouble(-0.2, 0.2)))
                    .receivers(60)
                    .data(Color.WHITE)
                    .spawn();
        }

    }

    public void removeSpeed(Player player) {
        championsManager.getEffects().removeEffect(player, EffectTypes.SPEED, getName());
    }

    private void startStampede(Player player) {
        StampedeData data = playerData.getOrDefault(player, new StampedeData(System.currentTimeMillis(), 0));
        data.setSprintTime(System.currentTimeMillis());
        playerData.put(player, data);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(DamageEvent event) {
        if (!(event.getDamagee() instanceof Player damagee)) return;
        playerData.remove(damagee);
        removeSpeed(damagee);
        startStampede(damagee);
    }

    @EventHandler
    public void onHit(DamageEvent event) {
        if (!(event.getDamager() instanceof Player damager)) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (damager.isSneaking()) return;

        StampedeData data = playerData.get(damager);
        if (data == null || data.getSprintStrength() < 1) return;

        event.setKnockback(false);
        int str = data.getSprintStrength();
        int level = getLevel(damager);

        damager.getWorld().playSound(damager.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, 1.0F, 1.5F);
        double knockbackMultiplier = 0.5 + (getBonusKnockback(level) * str);


        VelocityData velocityData = new VelocityData(UtilVelocity.getTrajectory2d(damager, event.getDamagee()), knockbackMultiplier, true, 0.0D, 0.4D, 1.0D, false);
        UtilVelocity.velocity(event.getDamagee(), damager, velocityData, VelocityType.KNOCKBACK);
        double additionalDamage = getDamage(level) * str;
        event.addModifier(new SkillDamageModifier.Flat(this, additionalDamage));

        playerData.remove(damager);
        removeSpeed(damager);
        startStampede(damager);
    }

    @Override
    public void loadSkillConfig() {
        durationPerStack = getConfig("durationPerStack", 4.0, Double.class);
        durationPerStackDecreasePerLevel = getConfig("durationPerStackDecreasePerLevel", 1.0, Double.class);
        damage = getConfig("damage", 0.5, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        maxSpeedStrength = getConfig("maxSpeedStrength", 3, Integer.class);
        knockbackIncreasePerLevel = getConfig("knockbackIncreasePerLevel", 0.0, Double.class);
        knockback = getConfig("knockback", 0.25, Double.class);
    }
}
