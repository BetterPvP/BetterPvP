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
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Hunters Thrill: its config and description. What it does is {@link HuntersThrillInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MOVEMENT, SkillTag.BUFF})
public class HuntersThrill extends Skill implements PassiveSkill {

    private double baseMaxTimeBetweenShots;

    private double maxTimeBetweenShotsIncreasePerLevel;

    private double baseDuration;

    private double durationIncreasePerLevel;

    private int maxConsecutiveHits;


    @Inject
    HuntersThrill(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Hunters Thrill";
    }

    @Override
    public Component[] getDescription(int level) {
        Component maxTimeBetweenShots = getValueComponent(this::getMaxTimeBetweenShots, level);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component speed = Translations.component("champions.skill.effect.speed",
                Component.text(UtilFormat.getRomanNumeral(maxConsecutiveHits))).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.hunters-thrill.description", maxTimeBetweenShots, duration, speed);
    }

    public double getMaxTimeBetweenShots(int level) {
        return baseMaxTimeBetweenShots + ((level - 1) * maxTimeBetweenShotsIncreasePerLevel);
    }

    public int getMaxConsecutiveHits() {
        return maxConsecutiveHits;
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }


    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        baseMaxTimeBetweenShots = getConfig("baseMaxTimeBetweenShots", 8.0, Double.class);
        maxTimeBetweenShotsIncreasePerLevel = getConfig("maxTimeBetweenShotsIncreasePerLevel", 1.0, Double.class);
        baseDuration = getConfig("baseDuration", 6.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);
        maxConsecutiveHits = getConfig("maxConsecutiveHits", 4, Integer.class);
    }

}
