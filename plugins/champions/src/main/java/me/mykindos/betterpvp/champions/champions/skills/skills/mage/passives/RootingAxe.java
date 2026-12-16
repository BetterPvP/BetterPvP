package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

/**
 * Rooting Axe: an axe hit roots a grounded enemy a block into the ground, so they can't jump for a while. Its behaviour
 * is {@link RootingAxeInteraction}; this class holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class RootingAxe extends Skill implements PassiveSkill, CooldownSkill {

    private double baseDuration;

    private double durationIncreasePerLevel;

    @Inject
    RootingAxe(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Rooting Axe";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.mage.rooting-axe.description", duration, cooldown);
    }

    public double getDuration(int level) {
        return baseDuration + ((level-1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }


    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 2.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);
    }
}
