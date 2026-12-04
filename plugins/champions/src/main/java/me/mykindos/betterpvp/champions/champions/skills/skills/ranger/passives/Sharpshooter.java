package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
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

/**
 * Sharpshooter: its config and description. What it does is {@link SharpshooterInteraction}.
 */
@Singleton
@SkillTags(SkillTag.DAMAGE)
public class Sharpshooter extends Skill implements PassiveSkill {

    private double baseDamage;
    private double damageIncreasePerLevel;
    private int maxConsecutiveHits;
    private int maxConsecutiveHitsIncreasePerLevel;
    private double duration;

    @Inject
    Sharpshooter(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Sharpshooter";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component maxConsecutiveHits = getValueComponent(this::getMaxConsecutiveHits, level, 0);
        return Translations.componentLines("champions.skill.ranger.sharpshooter.description", damage, maxConsecutiveHits);
    }

    public double getDamage(int level) {
        return baseDamage + (damageIncreasePerLevel * (level - 1));
    }

    public int getMaxConsecutiveHits(int level) {
        return maxConsecutiveHits + ((level - 1) * maxConsecutiveHitsIncreasePerLevel);
    }

    public double getDuration(int level) {
        return duration;
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        duration = getConfig("duration", 5.0, Double.class);
        maxConsecutiveHits = getConfig("maxConsecutiveHits", 5, Integer.class);
        baseDamage = getConfig("baseDamage", 1.5, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        maxConsecutiveHitsIncreasePerLevel = getConfig("maxConsecutiveHitsIncreasePerLevel", 0, Integer.class);
    }
}