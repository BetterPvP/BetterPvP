package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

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


/**
 * Frailty: its config and description. What it does is {@link FrailtyInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.OFFENSIVE})
public class Frailty extends Skill implements PassiveSkill {

    private double baseHealthPercent;

    private double healthPercentIncreasePerLevel;

    private double baseDamagePercent;

    private double damagePercentIncreasePerLevel;

    @Inject
    Frailty(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Frailty";
    }

    @Override
    public Component[] getDescription(int level) {
        Component healthPercent = Component.text(String.format("%.0f", getHealthPercent(level) * 100), NamedTextColor.GREEN);
        Component damagePercent = Component.text(String.format("%.0f", getDamagePercent(level) * 100), NamedTextColor.GREEN);
        return Translations.componentLines("champions.skill.warlock.frailty.description", healthPercent, damagePercent);
    }

    public double getHealthPercent(int level) {
        return baseHealthPercent + ((level - 1) * healthPercentIncreasePerLevel);
    }

    public double getDamagePercent(int level) {
        return baseDamagePercent + ((level - 1) * damagePercentIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    public void loadSkillConfig() {
        baseHealthPercent = getConfig("baseHealthPercent", 0.40, Double.class);
        healthPercentIncreasePerLevel = getConfig("healthPercentIncreasePerLevel", 0.10, Double.class);

        baseDamagePercent = getConfig("baseDamagePercent", 0.2, Double.class);
        damagePercentIncreasePerLevel = getConfig("damagePercentIncreasePerLevel", 0.05, Double.class);
    }

}
