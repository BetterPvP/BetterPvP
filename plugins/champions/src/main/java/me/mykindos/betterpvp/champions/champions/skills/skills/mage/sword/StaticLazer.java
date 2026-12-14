package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Static Lazer, a charge on right click with a sword: hold to charge, let go to fire a beam that explodes on the first
 * enemy or block it meets, hurting enemies near the blast by how charged it was. Its behaviour is
 * {@link StaticLazerInteraction}; this class holds its config, description and charge bar.
 */
@Singleton
@SkillTags({SkillTag.AREA, SkillTag.OFFENSIVE})
public class StaticLazer extends Skill implements ChargedSkill, EnergyChannelSkill, CooldownSkill {

    private final RunningSkills running;
    private final DisplayObject<Component> actionBarComponent;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseRange;
    private double rangeIncreasePerLevel;
    @Getter
    private double collisionRadius;
    @Getter
    private double explosionRadius;

    @Inject
    StaticLazer(Champions champions, ChampionsManager championsManager, RunningSkills running) {
        super(champions, championsManager);
        this.running = running;
        this.actionBarComponent = ChargeData.getActionBar(this, running);
    }

    @Override
    public String getName() {
        return "Static Lazer";
    }

    @Override
    public Component[] getDescription(int level) {
        Component chargePerSecond = Component.text(String.format("%.0f%%", getChargePerSecond(level) * 100), NamedTextColor.GREEN);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component range = getValueComponent(SkillStat.RANGE, this::getRange, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergyPerSecond, level);
        return Translations.componentLines("champions.skill.mage.static-lazer.description", chargePerSecond, damage, range, cooldown, energy);
    }

    private float getEnergyPerSecond(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    public float getRange(int level) {
        return (float) (baseRange + rangeIncreasePerLevel * (level - 1));
    }

    public double getDamage(int level) {
        return baseDamage + damageIncreasePerLevel * (level - 1);
    }

    /**
     * @return how much of a full charge one second of holding gives
     */
    public double getChargePerSecond(int level) {
        return baseCharge + chargeIncreasePerLevel * (level - 1);
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public float getBaseEnergy(int level) {
        return (float) (energy - energyDecreasePerLevel * (level - 1));
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1) * cooldownDecreasePerLevel;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        final Player player = gamer.getPlayer();
        return player != null && running.charge(player, this) == null && isHolding(player);
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.75, Double.class);
        baseRange = getConfig("baseRange", 15.0, Double.class);
        rangeIncreasePerLevel = getConfig("rangeIncreasePerLevel", 4.5, Double.class);
        collisionRadius = getConfig("collisionRadius", 1.8, Double.class);
        explosionRadius = getConfig("explosionRadius", 3.5, Double.class);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }
}
