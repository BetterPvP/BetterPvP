package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

/**
 * Blink: its config and description. What it does is {@link BlinkInteraction}.
 */
@Singleton
@SkillTags(SkillTag.MOVEMENT)
public class Blink extends Skill implements CooldownSkill {

    private int maxTravelDistance;
    private int distanceIncreasePerLevel;
    private int deblinkTime;
    private int deblinkTimeIncreasePerLevel;

    @Inject
    Blink(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Blink";
    }

    @Override
    public Component[] getDescription(int level) {
        Component dist = getValueComponent(SkillStat.RANGE, this::getMaxTravelDistance, level, 0);
        Component deblink = getValueComponent(this::getDeblinkTime, level, 0);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.assassin.blink.description",
                dist,
                deblink,
                cooldown
        );
    }

    public int getDeblinkTime(int level) {
        return deblinkTime + (level - 1) * deblinkTimeIncreasePerLevel;
    }

    public int getMaxTravelDistance(int level) {
        return maxTravelDistance + ((level - 1) * distanceIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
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
        maxTravelDistance = getConfig("maxTravelDistance", 14, Integer.class);
        distanceIncreasePerLevel = getConfig("distanceIncreasePerLevel", 0, Integer.class);
        deblinkTime = getConfig("deblinkTime", 4, Integer.class);
        deblinkTimeIncreasePerLevel = getConfig("deblinkTimeIncreasePerLevel", 0, Integer.class);
    }
}
