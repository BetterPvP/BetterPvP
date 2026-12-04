package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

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
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Biotic Quiver: its config and description. What it does is {@link BioticQuiverInteraction}.
 */
@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.DEBUFF, SkillTag.HEALTH, SkillTag.TEAM})
public class BioticQuiver extends Skill implements PassiveSkill, CooldownSkill {

    private double baseFriendlyHealthRestoredOnHit;
    private double friendlyHealthRestoredOnHitIncreasedPerLevel;
    private double baseNaturalRegenerationDisabledDuration;
    private double increaseNaturalRegenerationDisabledDurationPerLevel;

    @Inject
    BioticQuiver(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Biotic Quiver";
    }

    /*
    BEFORE:
    - shoot allies cleanses negative effects
    - Heals them with regen 3
    - shoot enemies give antiheal

     */
    @Override
    public Component[] getDescription(int level) {
        Component friendlyHealth = getValueComponent(SkillStat.HEALING, this::getFriendlyHealthRestoredOnHit, level);
        Component antiHealDuration = getValueComponent(this::getNaturalRegenerationDisabledDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component antiHeal = Translations.component("champions.skill.effect.anti-heal.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.biotic-quiver.description", friendlyHealth, antiHealDuration, cooldown, antiHeal);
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
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    public double getFriendlyHealthRestoredOnHit(int level) {
        return baseFriendlyHealthRestoredOnHit + ((level - 1) * friendlyHealthRestoredOnHitIncreasedPerLevel);
    }

    public double getNaturalRegenerationDisabledDuration(int level) {
        return baseNaturalRegenerationDisabledDuration + ((level - 1) * increaseNaturalRegenerationDisabledDurationPerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseFriendlyHealthRestoredOnHit = getConfig("baseFriendlyHealthRestoredOnHit", 6.0, Double.class);
        friendlyHealthRestoredOnHitIncreasedPerLevel = getConfig("friendlyHealthRestoredOnHitIncreasedPerLevel", 4.0, Double.class);
        baseNaturalRegenerationDisabledDuration = getConfig("baseNaturalRegenerationDisabledDuration", 3.0, Double.class);
        increaseNaturalRegenerationDisabledDurationPerLevel = getConfig("increaseNaturalRegenerationDisabledDurationPerLevel", 1.0, Double.class);
    }
}
