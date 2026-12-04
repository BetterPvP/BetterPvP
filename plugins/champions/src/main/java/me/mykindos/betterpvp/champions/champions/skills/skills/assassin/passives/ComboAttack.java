package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;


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
 * Combo Attack: its config and description. What it does is {@link ComboAttackInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class ComboAttack extends Skill implements PassiveSkill {

    private double baseDamageIncrement;
    private double damageIncrementPerLevel;
    private double baseMaxDamage;
    private double maxDamageIncrementPerLevel;
    private double duration;
    private double durationIncreasePerLevel;


    @Inject
    ComboAttack(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }


    @Override
    public String getName() {
        return "Combo Attack";
    }


    @Override
    public Component[] getDescription(int level) {
        Component increment = getValueComponent(this::getDamageIncrement, level);
        Component max = getValueComponent(this::getMaxDamageIncrement, level);
        Component duration = getValueComponent(this::getDuration, level);
        return Translations.componentLines(
                "champions.skill.assassin.combo-attack.description",
                increment,
                max,
                duration
        );
    }

    public double getMaxDamageIncrement(int level) {
        return baseMaxDamage + (level - 1) * maxDamageIncrementPerLevel;
    }

    double getDamageIncrement(int level) {
        return baseDamageIncrement + (level - 1) * damageIncrementPerLevel;
    }

    double getDuration(int level) {
        return duration + (level - 1) * durationIncreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }


    @Override
    public void loadSkillConfig() {
        baseDamageIncrement = getConfig("baseDamageIncrement", 1.0, Double.class);
        damageIncrementPerLevel = getConfig("damageIncrementPerLevel", 0.0, Double.class);
        baseMaxDamage = getConfig("baseMaxDamage", 2.0, Double.class);
        maxDamageIncrementPerLevel = getConfig("maxDamageIncrementPerLevel", 1.0, Double.class);
        duration = getConfig("duration", 1.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);
    }
}
