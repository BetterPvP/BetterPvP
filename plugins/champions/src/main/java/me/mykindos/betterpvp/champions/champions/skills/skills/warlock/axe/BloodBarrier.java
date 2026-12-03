package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Data;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.bloodeffects.BloodCircleEffect;
import me.mykindos.betterpvp.champions.champions.skills.types.BuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DefensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.HealthSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.TeamSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.math.VectorLine;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.HashMap;
import java.util.UUID;

@Singleton
public class BloodBarrier extends Skill implements InteractSkill, CooldownSkill, Listener, HealthSkill, TeamSkill, BuffSkill, DefensiveSkill {

    private final HashMap<UUID, ShieldData> shieldDataMap = new HashMap<>();

    private double baseDuration;

    private double durationIncreasePerLevel;
    private double baseRange;
    private double rangeIncreasePerLevel;
    private double baseDamageReduction;
    private double damageReductionPerLevel;
    private int baseNumAttacksToReduce;
    private int numAttacksToReducePerLevel;

    private double baseHealthReduction;
    private double healthReductionDecreasePerLevel;
    private double baseHealthReductionPerPlayerAffected;
    private double healthReductionPerPlayerAffectedDecreasePerLevel;

    @Inject
    BloodBarrier(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }


    @Override
    public String getName() {
        return "Blood Barrier";
    }

    @Override
    public Component[] getDescription(int level) {
        Component range = getValueComponent(this::getRange, level);
        Component numAttacks = getValueComponent(this::numAttacksToReduce, level, 0);
        Component damageReduction = getValueComponent(this::getDamageReduction, level, 0);
        Component duration = getValueComponent(this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component healthReduction = getValueComponent(this::getHealthReduction, level);
        Component healthReductionPerPlayer = getValueComponent(this::getHealthReductionPerPlayerAffected, level);
        return Translations.componentLines("champions.skill.warlock.blood-barrier.description", range, numAttacks, damageReduction, duration, cooldown, healthReduction, healthReductionPerPlayer);
    }

    public double getHealthReduction(int level) {
        return baseHealthReduction - ((level - 1) * healthReductionDecreasePerLevel);
    }

    public double getHealthReductionPerPlayerAffected(int level) {
        return baseHealthReductionPerPlayerAffected - ((level - 1) * healthReductionPerPlayerAffectedDecreasePerLevel);
    }

    public int numAttacksToReduce(int level) {
        return baseNumAttacksToReduce + ((level - 1) * numAttacksToReducePerLevel);
    }

    public double getRange(int level) {
        return baseRange + ((level - 1) * rangeIncreasePerLevel);
    }

    public double getDamageReduction(int level) {
        return baseDamageReduction + ((level - 1) * damageReductionPerLevel);
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }


    @EventHandler
    public void removeOnDeath(PlayerDeathEvent event) {
        shieldDataMap.remove(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(DamageEvent event) {
        if (event.getDamagee() instanceof Player player) {
            ShieldData shieldData = shieldDataMap.get(player.getUniqueId());
            if (shieldData != null) {
                event.addModifier(new SkillDamageModifier.Multiplier(this, (1 - shieldData.getDamageReduction())));
                shieldData.count--;
            }
        }
    }

    @UpdateEvent
    public void update() {
        if (shieldDataMap.isEmpty()) return;
        shieldDataMap.entrySet().removeIf(entry -> {
            if (entry.getValue().count <= 0) {
                return true;
            }

            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) return true;

            if (entry.getValue().getEndTime() - System.currentTimeMillis() <= 0) {
                UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.warlock.blood-barrier.expired");
                return true;
            }

            if (championsManager.getRoles().getRole(player).orElse(null) != entry.getValue().getRole()) {
                return true; // They swapped roles, remove effecdt
            }

            return false;
        });

        shieldDataMap.forEach((key, value) -> {
            Player player = Bukkit.getPlayer(key);
            if (player != null) {

                double oX = Math.sin(player.getTicksLived() / 10d);
                double oZ = Math.cos(player.getTicksLived() / 10d);
                Particle.DUST.builder().location(player.getLocation().add(oX, 0.7, oZ)).speed(0).color(200, 0, 0).receivers(30).spawn();
            }
        });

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
    public boolean canUse(Player player) {
        int level = getLevel(player);

        if (player.getHealth() - getHealthReduction(level) <= 1) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.not-enough-health", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            return false;
        }

        return true;
    }

    @Override
    public boolean activate(Player player, int level) {
        double healthReduction = getHealthReduction(level);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 2.0f, 1.0f);

        Role playerRole = championsManager.getRoles().getRole(player).orElse(null);
        shieldDataMap.put(player.getUniqueId(), new ShieldData((long) (getDuration(level) * 1000), numAttacksToReduce(level), getDamageReduction(level), playerRole));
        for (Player ally : UtilPlayer.getNearbyAllies(player, player.getLocation(), getRange(level))) {
            if (player.getHealth() - (healthReduction + getHealthReductionPerPlayerAffected(level)) < 1) {
                break;
            }

            Role allyRole = championsManager.getRoles().getRole(ally).orElse(null);
            shieldDataMap.put(ally.getUniqueId(), new ShieldData((long) (getDuration(level) * 1000), numAttacksToReduce(level), getDamageReduction(level), allyRole));
            healthReduction += getHealthReductionPerPlayerAffected(level);
        }

        UtilPlayer.slowHealth(champions, player, -healthReduction, 5, false);

        BloodCircleEffect.runEffect(player.getLocation().add(new Vector(0, 0.1, 0)), getRange(level), Color.fromRGB(255, 0, 0), Color.fromRGB(255, 100, 0));

        // Create icon
        final Location cp = player.getLocation().add(new Vector(0, 0.1, 0));
        final Collection<Player> receivers = cp.getWorld().getNearbyPlayers(cp, 48);
        double step = 0.15;
        int sides = 6;
        double in = 2;
        double rad = getRange(level) * 0.5;
        for (double r = rad; r <= 2*rad; r *= 1.5) {
            for (int i = 0; i < sides; i++) {
                Location l1 = new Location(cp.getWorld(), cp.getX() + (r-in) * (Math.sin(Math.toRadians(360.0 / sides * (i)))), cp.getY(), cp.getZ() + (r-in) * (Math.cos(Math.toRadians(360.0 / sides * (i)))));
                Location l2 = new Location(cp.getWorld(), cp.getX() + (r-in) * (Math.sin(Math.toRadians(360.0 / sides * (i + 1)))), cp.getY(), cp.getZ() + (r-in) * (Math.cos(Math.toRadians(360.0 / sides * (i + 1)))));
                for (Location l : VectorLine.withStepSize(l1, l2, step).toLocations()) {
                    Particle.DUST_COLOR_TRANSITION.builder()
                            .colorTransition(255, 255, 0, 255, 100, 0)
                            .location(l)
                            .receivers(receivers)
                            .spawn();
                }
            }
        }
        return true;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public void loadSkillConfig() {
        baseRange = getConfig("baseRange", 8.0, Double.class);
        rangeIncreasePerLevel = getConfig("rangeIncreasePerLevel", 1.0, Double.class);

        baseHealthReduction = getConfig("baseHealthReduction", 10.0, Double.class);
        healthReductionDecreasePerLevel = getConfig("healthReductionDecreasePerLevel", 1.0, Double.class);

        baseHealthReductionPerPlayerAffected = getConfig("baseHealthReductionPerPlayerAffected", 1.5, Double.class);
        healthReductionPerPlayerAffectedDecreasePerLevel = getConfig("healthReductionPerPlayerAffectedDecreasePerLevel", 0.0, Double.class);

        baseDuration = getConfig("baseDuration", 15.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 5.0, Double.class);

        baseDamageReduction = getConfig("damageReduction", 30.0, Double.class);
        damageReductionPerLevel = getConfig("damageReductionPerLevel", 0.0, Double.class);

        baseNumAttacksToReduce = getConfig("baseNumAttacksToReduce", 3, Integer.class);
        numAttacksToReducePerLevel = getConfig("numAttacksToReducePerLevel", 0, Integer.class);
    }

    @Data
    private static class ShieldData {

        private final long endTime;

        public int count;

        public double damageReduction;

        public Role role;

        public ShieldData(long length, int count, double damageReduction, Role role) {
            this.endTime = System.currentTimeMillis() + length;
            this.count = count;
            this.damageReduction = damageReduction;
            this.role = role;
        }

    }
}
