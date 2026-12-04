package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;

/**
 * Pestilence, a charged channel on right click with a sword: hold to charge, let go to send out a cloud that weakens
 * the enemies it touches, turning from each to the next. Its behaviour is {@link PestilenceInteraction}; this class
 * holds its config, description and charge bar.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.CROWD_CONTROL, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class Pestilence extends Skill implements ChannelledSkill, CooldownSkill, EnergyChannelSkill {

    private final DisplayObject<Component> actionBarComponent;

    private double weaknessDuration;
    private int weaknessLevel;
    private double weaknessDurationIncreasePerLevel;
    private double speed;
    private double radius;
    private double radiusIncreasePerLevel;
    @Getter
    private double hitboxSize;
    @Getter
    private double expirySeconds;

    @Inject
    Pestilence(Champions champions, ChampionsManager championsManager, RunningSkills running) {
        super(champions, championsManager);
        this.actionBarComponent = ChargeData.getActionBar(this, running);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    @Override
    public String getName() {
        return "Pestilence";
    }

    @Override
    public Component[] getDescription(int level) {
        Component weaknessDuration = getValueComponent(SkillStat.DURATION, this::getWeaknessDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergyPerSecond, level);
        Component pestilence = Translations.component("champions.skill.mage.pestilence.name").color(NamedTextColor.WHITE);
        Component weakness = Translations.component("champions.skill.effect.weakness",
                Component.text(UtilFormat.getRomanNumeral(getWeaknessLevel(level)))).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.pestilence.description", weaknessDuration, cooldown, energy, pestilence, weakness);
    }

    public double getWeaknessDuration(int level) {
        return weaknessDuration + ((level - 1) * weaknessDurationIncreasePerLevel);
    }

    private float getEnergyPerSecond(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    public double getRadius(int level) {
        return radius + ((level - 1) * radiusIncreasePerLevel);
    }

    public double getSpeed(int level) {
        return speed;
    }

    public int getWeaknessLevel(int level) {
        return weaknessLevel;
    }

    /**
     * @return how much of a full charge one second of holding gives
     */
    public double getChargePerSecond(int level) {
        return (0.1 + (level - 1) * 0.05) * 5;
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        weaknessDuration = getConfig("weaknessDuration", 3.0, Double.class);
        weaknessDurationIncreasePerLevel = getConfig("weaknessDurationIncreasePerLevel", 0.5, Double.class);
        weaknessLevel = getConfig("weaknessLevel", 1, Integer.class);
        speed = getConfig("speed", 1.0, Double.class);
        radius = getConfig("radius", 8.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        hitboxSize = getConfig("hitboxSize", 0.7, Double.class);
        expirySeconds = getConfig("expirySeconds", 2.0, Double.class);
    }

    @Override
    public float getBaseEnergy(int level) {
        return energy;
    }
}

