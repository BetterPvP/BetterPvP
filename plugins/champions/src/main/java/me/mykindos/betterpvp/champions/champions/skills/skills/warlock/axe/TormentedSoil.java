package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Data;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.AreaOfEffectSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.HealthSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.TeamSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;

@Singleton
public class TormentedSoil extends Skill implements InteractSkill, CooldownSkill, Listener, HealthSkill, AreaOfEffectSkill, OffensiveSkill, TeamSkill {

    private final List<Torment> tormentList = new ArrayList<>();

    private double baseDuration;
    private double durationIncreasePerLevel;
    private double baseRange;
    private double rangeIncreasePerLevel;
    private double baseDamageIncrease;
    private double damageIncreasePerLevel;
    private double baseHealthReduction;
    private double healthReductionDecreasePerLevel;

    @Inject
    TormentedSoil(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }


    @Override
    public String getName() {
        return "Tormented Soil";
    }

    @Override
    public Component[] getDescription(int level) {
        Component healthReduction = getValueComponent(this::getHealthReduction, level);
        Component duration = getValueComponent(this::getDuration, level);
        Component damageIncrease = getValueComponent(this::getDamageIncrease, level, 0);
        Component range = getValueComponent(this::getRange, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.warlock.tormented-soil.description", healthReduction, duration, damageIncrease, range, cooldown);
    }

    public double getHealthReduction(int level) {
        return baseHealthReduction - ((level - 1) * healthReductionDecreasePerLevel);
    }

    public double getRange(int level) {
        return baseRange + ((level - 1) * rangeIncreasePerLevel);
    }

    public double getDamageIncrease(int level) {
        return baseDamageIncrease + ((level - 1) * damageIncreasePerLevel);
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }


    @EventHandler
    public void onDamage(DamageEvent event) {
        for (Torment torment : tormentList) {
            if (!torment.getLocation().getWorld().equals(event.getDamagee().getLocation().getWorld())) {
                continue;
            }
            for (LivingEntity target : UtilEntity.getNearbyEnemies(torment.getCaster(), torment.getLocation(), getRange(torment.getLevel()))) {
                if (target.equals(event.getDamagee())) {
                    final double damage = 1 + getDamageIncrease(torment.getLevel());
                    event.addModifier(new SkillDamageModifier.Multiplier(this, damage));
                    return;
                }
            }
        }
    }

    @UpdateEvent(delay = 500)
    public void onUpdate() {
        ListIterator<Torment> it = tormentList.listIterator();
        while (it.hasNext()) {
            Torment torment = it.next();

            if (UtilTime.elapsed(torment.getCastTime(), (long) (getDuration(torment.getLevel()) * 1000)) || torment.getCaster() == null) {
                it.remove();
                continue;
            }

            final int particleRadius = 30;
            final double size = getRange(torment.getLevel());
            final int particles = 50;
            final int teamColor = 5;

            final List<KeyValue<Player, EntityProperty>> nearbyPlayers = UtilPlayer.getNearbyPlayers(torment.getCaster(), torment.getLocation(), particleRadius, EntityProperty.ALL);

            final List<Player> enemies = nearbyPlayers.stream()
                    .filter(kv -> kv.getValue().equals(EntityProperty.ENEMY))
                    .map(KeyValue::getKey)
                    .toList();
            final List<Player> allies = new ArrayList<>(List.of(torment.getCaster()));
            allies.addAll(nearbyPlayers.stream()
                    .filter(kv -> kv.getValue().equals(EntityProperty.FRIENDLY))
                    .map(KeyValue::getKey)
                    .toList()
            );
            final Location loc = torment.getLocation().clone();
            for (int i = 0; i < particles; i++) {
                double angle, x, z;
                angle = 2 * Math.PI * i / particles;
                x = Math.cos(angle) * size;
                z = Math.sin(angle) * size;

                loc.add(x, 0, z);

                if (BlockKinds.airFoliage(loc.getBlock()) && !loc.getBlock().isLiquid()) {
                    loc.subtract(0, 1, 0);
                }
                if (BlockKinds.solid(loc.getBlock())) {
                    loc.add(0, 1, 0);
                }

                if (i % teamColor == 0) {
                    //show allie based particles for better identification
                    Particle.DUST.builder().color(Color.RED).location(loc).receivers(enemies).speed(0).spawn();
                    Particle.DUST.builder().color(Color.GREEN).location(loc).receivers(allies).speed(0).spawn();
                } else {
                    Particle.END_ROD.builder().location(loc).receivers(particleRadius).speed(0).spawn();
                }
                loc.subtract(x, 0, z);

            }
        }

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

        double healthReduction = getHealthReduction(level);
        UtilPlayer.slowHealth(champions, player, -healthReduction, 5, false);

        Location loc = player.getLocation().clone();
        if (!BlockKinds.solid(loc.getBlock())) {
            for (int i = 0; i < 10; i++) {
                loc.subtract(0, 1, 0);
                if (BlockKinds.solid(loc.getBlock())) {
                    break;
                }
            }
        }
        tormentList.add(new Torment(player, loc.add(0, 0.5, 0), level));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, 2f, 1.3f);
        return true;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 7.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);
        baseRange = getConfig("baseRange", 5.0, Double.class);
        rangeIncreasePerLevel = getConfig("rangeIncreasePerLevel", 0.5, Double.class);
        baseDamageIncrease = getConfig("baseDamageIncrease", 0.33, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
        baseHealthReduction = getConfig("baseHealthReduction", 9.0, Double.class);
        healthReductionDecreasePerLevel = getConfig("healthReductionDecreasePerLevel", 1.0, Double.class);
    }

    @Override
    public boolean canUse(Player player) {
        int level = getLevel(player);
        double proposedHealth = player.getHealth() - getHealthReduction(level);

        if (proposedHealth <= 1) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.not-enough-health", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            return false;
        }

        return true;
    }

    @Data
    private static class Torment {

        private final Player caster;
        private final Location location;
        private final int level;
        private long castTime = System.currentTimeMillis();

    }
}
