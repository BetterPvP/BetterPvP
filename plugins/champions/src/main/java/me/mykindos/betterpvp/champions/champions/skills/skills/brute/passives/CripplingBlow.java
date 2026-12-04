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
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Crippling Blow: its config and description. What it does is {@link CripplingBlowInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DEBUFF})
public class CripplingBlow extends Skill implements PassiveSkill {

    private double baseDuration;
    private double durationIncreasePerLevel;
    @Getter
    private int slownessStrength;

    @Inject
    CripplingBlow(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Crippling Blow";
    }

    @Override
    public Component[] getDescription(int level) {
        Component slowness = Component.text(
                UtilFormat.getRomanNumeral(slownessStrength),
                NamedTextColor.YELLOW
        );
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        return Translations.componentLines(
                "champions.skill.brute.crippling-blow.description",
                slowness,
                duration
        );
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 2.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.5, Double.class);
        slownessStrength = getConfig("slownessStrength", 1, Integer.class);
    }
}
