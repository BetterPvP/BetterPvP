package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;

/**
 * Wolfs Fury: its config and description. What it does is {@link WolfsFuryInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.BUFF, SkillTag.OFFENSIVE})
public class WolfsFury extends Skill implements CooldownSkill {
    private double baseDuration;
    private double durationIncreasePerLevel;
    private int strengthLevel;
    private int baseMissedSwings;
    private int strengthLevelIncreasePerLevel;
    private double missedSwingsIncreasePerLevel;

    @Inject
    WolfsFury(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Wolfs Fury";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component maxMissedSwings = getValueComponent(this::getMaxMissedSwings, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component strengthII = Translations.component("champions.skill.effect.strength",
                Component.text("II")).color(NamedTextColor.WHITE);
        Component strength = Translations.component("champions.skill.effect.strength.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.wolfs-fury.description", duration, maxMissedSwings, cooldown, strengthII, strength);
    }

    public double getDuration(int level) {
        return baseDuration + (level - 1) * durationIncreasePerLevel;
    }

    public double getMaxMissedSwings(int level) {
        return baseMissedSwings + ((level - 1) * missedSwingsIncreasePerLevel);
    }

    public int getStrengthLevel(int level){
        return strengthLevel + ((level - 1) * strengthLevelIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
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
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 5.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);
        baseMissedSwings = getConfig("baseMissedSwings", 4, Integer.class);
        missedSwingsIncreasePerLevel = getConfig("missedSwingsIncreasePerLevel", 2, Integer.class);
        strengthLevel = getConfig("strengthLevel", 2, Integer.class);
        strengthLevelIncreasePerLevel = getConfig("strengthLevelIncreasePerLevel", 0, Integer.class);
    }
}