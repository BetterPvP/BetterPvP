package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Impotence: its config and description. What it does is {@link ImpotenceInteraction}.
 */
@Singleton
@SkillTags(SkillTag.DEFENSIVE)
public class Impotence extends Skill implements PassiveSkill {

    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseDecrease;
    private double baseDecreasePerPlayer;
    private double decreaseIncreasePerLevel;
    private int maxEnemies;

    @Inject
    Impotence(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Impotence";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component maxEnemies = getValueComponent(this::getMaxEnemies, level);
        Component reduction1 = Component.text(String.format("%.1f", calculateReduction(level, 1) * 100), NamedTextColor.GREEN);
        Component reduction2 = Component.text(String.format("%.1f", calculateReduction(level, 2) * 100), NamedTextColor.GREEN);
        Component reduction3 = Component.text(String.format("%.1f", calculateReduction(level, 3) * 100), NamedTextColor.GREEN);
        return Translations.componentLines("champions.skill.warlock.impotence.description", radius, maxEnemies, reduction1, reduction2, reduction3);
    }

    double getRadius(int level) {
        return baseRadius + (level - 1) * radiusIncreasePerLevel;
    }

    private double getMaxEnemies(int level) {
        return maxEnemies;
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    double calculateReduction(int level, int nearby) {
        return (baseDecrease + (level - 1) * decreaseIncreasePerLevel) + (Math.min(nearby, maxEnemies) * baseDecreasePerPlayer);
    }

    @Override
    public void loadSkillConfig() {
        baseRadius = getConfig("baseRadius", 4.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 1.0, Double.class);

        baseDecrease = getConfig("baseDecrease", 0.15, Double.class);
        baseDecreasePerPlayer = getConfig("baseDecreasePerPlayer", 0.05, Double.class);
        decreaseIncreasePerLevel = getConfig("decreaseIncreasePerLevel", 0.0, Double.class);

        maxEnemies = getConfig("maxEnemies", 3, Integer.class);
    }
}
