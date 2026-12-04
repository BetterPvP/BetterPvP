package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Bloodlust: its config and description. What it does is {@link BloodlustInteraction}.
 */
@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.HEALTH})
public class Bloodlust extends Skill implements PassiveSkill {

    private double baseDuration;
    private double durationIncreasePerLevel;
    private int maxStacks;
    private double health;

    @Inject
    Bloodlust(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Bloodlust";
    }

    @Override
    public Component[] getDescription(int level) {
        Component health = getValueComponent(SkillStat.HEALING, this::getHealth, level);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component stacks = getValueComponent(this::getMaxStacks, level, 0);
        Component[] components = Translations.componentLines(
                "champions.skill.brute.bloodlust.description",
                health,
                duration,
                stacks
        );
        Component strength = Translations.component("champions.skill.effect.strength.name").color(NamedTextColor.WHITE);
        Component[] detail = Translations.componentLines(
                "champions.skill.brute.bloodlust.detail",
                strength,
                Component.text("1.5", NamedTextColor.GREEN)
        );
        Component[] result = new Component[components.length + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        System.arraycopy(detail, 0, result, components.length, detail.length);
        return result;
    }

    public double getDuration(int level) {
        return baseDuration + (durationIncreasePerLevel * (level - 1));
    }

    public double getHealth(int level) {
        return health;
    }

    public int getMaxStacks(int level) {
        return maxStacks;
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 5.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        maxStacks = getConfig("maxStacks", 3, Integer.class);
        health = getConfig("health", 10.0, Double.class);
    }
}
