package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;

/**
 * Blizzard, a channel on right click with a sword: while the mage holds right click, it sprays snowballs that push
 * enemies along and slow them, and pushes the mage back. Its behaviour is {@link BlizzardInteraction}; this class
 * holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.CROWD_CONTROL})
public class Blizzard extends Skill implements ChannelledSkill, EnergyChannelSkill {

    @Getter
    private int slowStrength;
    private double baseSlowDuration;
    private double slowDurationIncreasePerLevel;
    private double pushForwardStrength;
    private double pushForwardIncreasePerLevel;
    private double pushUpwardStrength;
    private double pushUpwardIncreasePerLevel;
    private double pushbackVerticalStrength;
    private double pushVerticalIncreasePerLevel;
    private double pushbackHorizontalStrength;
    private double pushHorizontalIncreasePerLevel;
    @Getter
    private double initialEnergyCost;
    private double horizontalSpread;
    private double horizontalSpreadIncreasePerLevel;
    private double verticalSpread;
    private double verticalSpreadIncreasePerLevel;

    @Inject
    Blizzard(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }


    @Override
    public String getName() {
        return "Blizzard";
    }

    @Override
    public Component[] getDescription(int level) {
        Component slowDuration = getValueComponent(SkillStat.DURATION, this::getSlowDuration, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component slownessIII = Translations.component("champions.skill.effect.slowness",
                Component.text("III")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.blizzard.description", slowDuration, energy, slownessIII);
    }

    public double getSlowDuration(int level) {
        return baseSlowDuration + ((level - 1) * slowDurationIncreasePerLevel);
    }

    public double getPushForwardStrength(int level) {
        return pushForwardStrength + ((level - 1) * pushForwardIncreasePerLevel);
    }

    public double getPushUpwardStrength(int level) {
        return pushUpwardStrength + ((level - 1) * pushUpwardIncreasePerLevel);
    }

    public double getPushbackHorizontalStrength(int level) {
        return pushbackHorizontalStrength + ((level - 1) * pushHorizontalIncreasePerLevel);
    }

    public double getPushbackVerticalStrength(int level) {
        return pushbackVerticalStrength + ((level - 1) * pushVerticalIncreasePerLevel);
    }

    public double getHorizontalSpread(int level) {
        return horizontalSpread + ((level - 1) * horizontalSpreadIncreasePerLevel);
    }

    public double getVerticalSpread(int level) {
        return verticalSpread + ((level - 1) * verticalSpreadIncreasePerLevel);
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
    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public void loadSkillConfig() {
        initialEnergyCost = getConfig("initialEnergyCost", 20.0, Double.class);
        baseSlowDuration = getConfig("baseSlowDuration", 2.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.25, Double.class);
        slowStrength = getConfig("slowStrength", 3, Integer.class);
        pushForwardStrength = getConfig("pushForwardStrength", 0.3, Double.class);
        pushUpwardStrength = getConfig("pushUpwardStrength", 0.15, Double.class);
        pushForwardIncreasePerLevel = getConfig("pushForwardIncreasePerLevel", 0.0, Double.class);
        pushUpwardIncreasePerLevel = getConfig("pushUpwardIncreasePerLevel", 0.0, Double.class);
        pushbackVerticalStrength = getConfig("pushbackVerticalStrength", 0.1, Double.class);
        pushbackHorizontalStrength = getConfig("pushbackHorizontalStrength", 0.06, Double.class);
        pushVerticalIncreasePerLevel = getConfig("pushbackVerticalIncreasePerLevel", 0.0, Double.class);
        pushHorizontalIncreasePerLevel = getConfig("pushbackHorizontalIncreasePerLevel", 0.0, Double.class);
        horizontalSpread = getConfig("horizontalSpread", 0.1, Double.class);
        horizontalSpreadIncreasePerLevel = getConfig("horizontalSpreadIncreasePerLevel", 0.0, Double.class);
        verticalSpread = getConfig("verticalSpread", 0.05, Double.class);
        verticalSpreadIncreasePerLevel = getConfig("verticalSpreadIncreasePerLevel", 0.0, Double.class);
    }
}