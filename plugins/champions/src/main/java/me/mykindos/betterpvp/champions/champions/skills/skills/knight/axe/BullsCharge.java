package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;


@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.MOVEMENT, SkillTag.BUFF, SkillTag.DEBUFF})
/**
 * Bulls Charge: its config and description. What it does is {@link BullsChargeInteraction}.
 */
@Getter
public class BullsCharge extends Skill implements CooldownSkill {

    private double speedDuration;
    private double speedDurationIncreasePerLevel;

    private double slowDuration;
    private double slowDurationIncreasePerLevel;

    private int speedStrength;

    private int slownessStrength;

    @Inject
    BullsCharge(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Bulls Charge";
    }

    @Override
    public Component[] getDescription(int level) {
        Component speed = Translations.component("champions.skill.effect.speed",
                Component.text(UtilFormat.getRomanNumeral(speedStrength))).color(NamedTextColor.WHITE);
        Component speedDuration = getValueComponent(SkillStat.DURATION, this::getSpeedDuration, level);
        Component slowness = Translations.component("champions.skill.effect.slowness",
                Component.text(UtilFormat.getRomanNumeral(slownessStrength))).color(NamedTextColor.WHITE);
        Component slowDuration = getValueComponent(SkillStat.DURATION, this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.bulls-charge.description",
                speed,
                speedDuration,
                slowness,
                slowDuration,
                cooldown
        );
    }

    public double getSpeedDuration(int level) {
        return speedDuration + (level - 1) * speedDurationIncreasePerLevel;
    }

    public double getSlowDuration(int level) {
        return slowDuration + (level - 1) * slowDurationIncreasePerLevel;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1) * cooldownDecreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public void loadSkillConfig() {
        speedDuration = getConfig("speedDuration", 5.0, Double.class);
        speedDurationIncreasePerLevel = getConfig("speedDurationIncreasePerLevel", 0.0, Double.class);
        speedStrength = getConfig("speedStrength", 3, Integer.class);

        slowDuration = getConfig("slowDuration", 3.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.0, Double.class);
        slownessStrength = getConfig("slownessStrength", 3, Integer.class);
    }

}
