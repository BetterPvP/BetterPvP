package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import lombok.Getter;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;


/**
 * Arctic Armour, toggled by dropping a weapon: while it is on, the mage and allies around them resist damage, water
 * around them freezes for a while, and the mage's melee hits slow. Its behaviour is {@link ArcticArmourInteraction};
 * this class holds its config, description and whether it is on.
 */
@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.DEBUFF, SkillTag.DEFENSIVE, SkillTag.TEAM, SkillTag.WORLD})
public class ArcticArmour extends MageToggle {

    private int baseRadius;
    private int radiusIncreasePerLevel;
    private double baseDuration;
    private double durationIncreasePerLevel;
    @Getter
    private int resistanceStrength;
    @Getter
    private int slownessStrength;
    private double slowDuration;
    private double slowDurationIncreasePerLevel;

    @Inject
    ArcticArmour(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager, state);
    }

    @Override
    protected @NotNull String onMessageKey() {
        return "champions.skill.mage.arctic-armour.on";
    }

    @Override
    public String getName() {
        return "Arctic Armour";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component slowDuration = getValueComponent(this::getSlowDuration, level);
        Component energyStartCost = getValueComponent(SkillStat.ENERGY, this::getEnergyStartCost, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component resistanceI = Translations.component("champions.skill.effect.resistance",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component slownessI = Translations.component("champions.skill.effect.slowness",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component resistance = Translations.component("champions.skill.effect.resistance.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.arctic-armour.description", radius, slowDuration, energyStartCost, energy, resistanceI, slownessI, resistance);
    }

    public int getRadius(int level) {
        return baseRadius + ((level - 1) * radiusIncreasePerLevel);
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }
    public double getSlowDuration(int level) {
        return slowDuration + ((level-1) * slowDurationIncreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseRadius = getConfig("baseRadius", 4, Integer.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 1, Integer.class);
        baseDuration = getConfig("baseDuration", 2.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);

        resistanceStrength = getConfig("resistanceStrength", 1, Integer.class);
        slownessStrength = getConfig("slownessStrength", 1, Integer.class);
        slowDuration = getConfig("slowDuration", 2.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.5, Double.class);
    }

}