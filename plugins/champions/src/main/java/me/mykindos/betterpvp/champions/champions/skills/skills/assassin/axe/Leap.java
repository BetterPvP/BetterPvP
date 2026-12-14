package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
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
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Leap: its config and description. What it does is {@link LeapInteraction}.
 */
@Singleton
@Getter
@SkillTags(SkillTag.MOVEMENT)
public class Leap extends Skill implements CooldownSkill {

    private double leapStrength;
    private double wallKickStrength;
    private double wallKickInternalCooldown;
    private double wallkickEnergyCost;
    private double fallDamageLimit;

    @Inject
    Leap(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Leap";
    }

    @Override
    public Component[] getDescription(int level) {
        final Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        final Component slowed = Translations.component("champions.skill.effect.slowed.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.assassin.leap.description", cooldown, slowed);
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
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
    public void loadSkillConfig() {
        leapStrength = getConfig("leapStrength", 1.3, Double.class);
        wallKickStrength = getConfig("wallKickStrength", 0.75, Double.class);
        wallKickInternalCooldown = getConfig("wallKickInternalCooldown", 0.5, Double.class);
        wallkickEnergyCost = getConfig("wallkickEnergyCost", 35.0, Double.class);
        fallDamageLimit = getConfig("fallDamageLimit", 8.0, Double.class);
    }
}
