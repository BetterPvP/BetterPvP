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


/**
 * Vengeance: its config and description. What it does is {@link VengeanceInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Vengeance extends Skill implements PassiveSkill {
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseMaxDamage;
    private double maxDamageIncreasePerLevel;
    private double expirationTime;
    private double expirationTimeIncreasePerLevel;

    @Inject
    Vengeance(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Vengeance";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component maxDamage = getValueComponent(this::getMaxDamage, level);
        Component expiration = getValueComponent(this::getExpirationTime, level);
        return Translations.componentLines(
                "champions.skill.knight.vengeance.description",
                damage,
                maxDamage,
                expiration
        );
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getMaxDamage(int level) {
        return baseMaxDamage + ((level - 1) * maxDamageIncreasePerLevel);
    }

    public double getExpirationTime(int level) {
        return expirationTime;
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 0.75, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.25, Double.class);
        baseMaxDamage = getConfig("baseMaxDamage", 1.5, Double.class);
        maxDamageIncreasePerLevel = getConfig("maxDamageIncreasePerLevel", 0.5, Double.class);
        expirationTime = getConfig("expirationTime", 6.0, Double.class);
        expirationTimeIncreasePerLevel = getConfig("expirationTimeIncreasePerLevel", 0.0, Double.class);
    }

}
