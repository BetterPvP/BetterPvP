package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import lombok.Getter;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;

@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class LevitatingShot extends Skill implements PreparedArrowSkill {

    private double baseDuration;

    private double durationIncreasePerLevel;

    @Getter
    private int levitationStrength;

    @Inject
    LevitatingShot(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Levitating Shot";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component levitationIV = Translations.component("champions.skill.effect.levitation",
                Component.text("IV")).color(NamedTextColor.WHITE);
        Component levitation = Translations.component("champions.skill.effect.levitation.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.levitating-shot.description", duration, cooldown, levitationIV, levitation);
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

        return SkillType.BOW;
    }

    @Override
    public double getBaseCooldown(int level) {

        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 1.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.5, Double.class);

        levitationStrength = getConfig("levitationStrength", 4, Integer.class);
    }
}
