package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.HashMap;

@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.FIRE})
public class Immolate extends ActiveToggleSkill implements EnergySkill, ThrowableListener {

    private double baseFireTickDuration;
    private double fireTickDurationIncreasePerLevel;
    private double baseFireTrailDuration;
    private double fireTrailDurationIncreasePerLevel;
    private int speedStrength;
    private int strengthLevel;
    private int vulnerabilityStrength;

    @Inject
    Immolate(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Immolate";
    }

    @Override
    public Component[] getDescription(int level) {
        Component fireTickDuration = getValueComponent(this::getFireTickDuration, level);
        Component energyStartCost = getValueComponent(SkillStat.ENERGY, this::getEnergyStartCost, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component speedI = Translations.component("champions.skill.effect.speed",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component strengthI = Translations.component("champions.skill.effect.strength",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component vulnerabilityI = Translations.component("champions.skill.effect.vulnerability",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component strength = Translations.component("champions.skill.effect.strength.name").color(NamedTextColor.WHITE);
        Component vulnerability = Translations.component("champions.skill.effect.vulnerability.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.immolate.description", fireTickDuration, energyStartCost, energy, speedI, strengthI, vulnerabilityI, strength, vulnerability);
    }

    public double getFireTickDuration(int level) {
        return baseFireTickDuration + ((level-1) * fireTickDurationIncreasePerLevel);
    }

    public double getFireTrailDuration(int level) {
        return baseFireTrailDuration + ((level-1) * fireTrailDurationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }


    @Override
    public boolean process(Player player) {

        HashMap<String, Long> updateCooldowns = updaterCooldowns.get(player.getUniqueId());

        if (updateCooldowns.getOrDefault("audio", 0L) < System.currentTimeMillis()) {
            audio(player);
            updateCooldowns.put("audio", System.currentTimeMillis() + 1000);
        }

        if (updateCooldowns.getOrDefault("fire", 0L) < System.currentTimeMillis()) {
            fire(player);
            updateCooldowns.put("fire", System.currentTimeMillis() + 100);
        }

        return doImmolate(player);
    }

    @Override
    public void toggleActive(Player player) {
        if (championsManager.getEnergy().use(player, getName(), (float) stat(player, SkillStat.ENERGY, getEnergyStartCost(player.getLevel())), false)) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.mage.immolate.on", Translations.component("champions.skill.toggle.on").color(NamedTextColor.GREEN));
        } else {
            cancel(player);
        }
    }

    @Override
    public void cancel(Player player, String reason) {
        super.cancel(player, reason);

        championsManager.getEffects().removeEffect(player, EffectTypes.VULNERABILITY, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.SPEED, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.FIRE_RESISTANCE, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.STRENGTH, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.VULNERABILITY, getName());

    }


    private void audio(Player player) {
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_LAVA_EXTINGUISH, 0.3F, 0.0F);
    }

    private void fire(Player player) {

        Item fire = player.getWorld().dropItem(player.getLocation().add(0.0D, 0.5D, 0.0D), new ItemStack(Material.BLAZE_POWDER));
        int level = getLevel(player);
        ThrowableItem throwableItem = new ThrowableItem(this, fire, player, getName(), (long) (getFireTrailDuration(level) * 1000L));
        throwableItem.setRemoveInWater(true);
        championsManager.getThrowables().addThrowable(throwableItem);

        fire.setVelocity(new Vector((Math.random() - 0.5D) / 3.0D, Math.random() / 3.0D, (Math.random() - 0.5D) / 3.0D));

        World world = player.getWorld();
        Location location = player.getLocation();
        int particleCount = 10;
        world.spawnParticle(Particle.FLAME, location, particleCount, 0.5, 0.5, 0.5, 0.05);

    }

    private boolean doImmolate(Player player) {

        int level = getLevel(player);
        if (level <= 0) {
            return false;
        } else if (!championsManager.getEnergy().use(player, getName(), getEnergy(player, level) / 20, true)) {
            return false;
        } else if (championsManager.getEffects().hasEffect(player, EffectTypes.SILENCE) && !canUseWhileSilenced()) {
            return false;
        } else {
            championsManager.getEffects().addEffect(player, EffectTypes.SPEED, getName(), speedStrength, 1250, true);
            championsManager.getEffects().addEffect(player, EffectTypes.FIRE_RESISTANCE, getName(), 1, 1250, true);
            championsManager.getEffects().addEffect(player, EffectTypes.STRENGTH, getName(), strengthLevel, 1250, true);
            championsManager.getEffects().addEffect(player, EffectTypes.VULNERABILITY, getName(), vulnerabilityStrength, 1250, true);
        }

        return true;

    }

    @Override
    public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
        if (!(thrower instanceof Player damager)) return;
        if (hit.getFireTicks() > 0) return;
        int level = getLevel(damager);
        UtilEntity.setFire(hit, thrower, (long) (1000L * getFireTickDuration(level)));
    }

    @EventHandler
    public void Combust(EntityCombustEvent e) {
        if (e.getEntity() instanceof Player player) {
            if (active.contains(player.getUniqueId())) {
                e.setCancelled(true);
            }
        }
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
        baseFireTickDuration = getConfig("baseFireTickDuration", 4.0, Double.class);
        fireTickDurationIncreasePerLevel = getConfig("fireTickDurationIncreasePerLevel", 0.0, Double.class);
        baseFireTrailDuration = getConfig("baseFireTrailDuration", 2.0, Double.class);
        fireTrailDurationIncreasePerLevel = getConfig("fireTrailDurationIncreasePerLevel", 0.0, Double.class);
        speedStrength = getConfig("speedStrength", 1, Integer.class);
        strengthLevel = getConfig("strengthLevel", 1, Integer.class);
        vulnerabilityStrength = getConfig("vulnerabilityStrength", 1, Integer.class);
    }
}
