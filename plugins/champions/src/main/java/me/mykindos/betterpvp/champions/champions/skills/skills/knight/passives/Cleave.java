package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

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
import net.kyori.adventure.text.format.NamedTextColor;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.MELEE;

/**
 * Cleave: its config and description. What it does is {@link CleaveInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.CROWD_CONTROL, SkillTag.OFFENSIVE})
public class Cleave extends Skill implements PassiveSkill {

    private double baseDistance;
    private double distanceIncreasePerLevel;
    private double percentageOfDamage;
    private double percentageOfDamageIncreasePerLevel;
    private int maxEnemiesHit;
    private int maxEnemiesHitIncreasePerLevel;

    @Inject
    Cleave(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Cleave";
    }

    @Override
    public Component[] getDescription(int level) {
        Component percentage = getValueComponent(this::getPercentageOfDamage, level, 100, 0, "%");
        Component distance = getValueComponent(this::getDistance, level);
        Component enemies = Component.text(
                String.valueOf(getMaxEnemiesHit(level)),
                NamedTextColor.YELLOW
        );
        return Translations.componentLines(
                "champions.skill.knight.cleave.description",
                percentage,
                distance,
                enemies
        );
    }

    public double getPercentageOfDamage(int level) {
        return percentageOfDamage + ((level - 1) * percentageOfDamageIncreasePerLevel);
    }

    public int getMaxEnemiesHit(int level) {
        return maxEnemiesHit + ((level - 1) * maxEnemiesHitIncreasePerLevel);
    }

    public double getDistance(int level) {
        return baseDistance + ((level - 1) * distanceIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        baseDistance = getConfig("baseDistance", 3.0, Double.class);
        distanceIncreasePerLevel = getConfig("distanceIncreasePerLevel", 0.0, Double.class);
        percentageOfDamage = getConfig("percentageOfDamage", 0.5, Double.class);
        percentageOfDamageIncreasePerLevel = getConfig("percentageOfDamageIncreasePerLevel", 0.25, Double.class);
        maxEnemiesHit = getConfig("maxEnemiesHit", 5, Integer.class);
        maxEnemiesHitIncreasePerLevel = getConfig("maxEnemiesHitIncreasePerLevel", 0, Integer.class);
    }
}
