package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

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
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Takedown: its config and description. What it does is {@link TakedownInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.MOVEMENT, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class Takedown extends Skill implements CooldownSkill {

    private double damage;
    private double baseDuration;
    private double durationIncreasePerLevel;
    @Getter
    private int slownessStrength;
    private double recoilDamage;
    private double recoilDamageIncreasePerLevel;
    private double damageIncreasePerLevel;
    @Getter
    private double velocityStrength;
    @Getter
    private double fallDamageLimit;

    @Inject
    Takedown(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Takedown";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component slowness = Component.text(
                UtilFormat.getRomanNumeral(slownessStrength),
                NamedTextColor.YELLOW
        );
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.brute.takedown.description",
                damage,
                slowness,
                duration,
                cooldown
        );
    }

    public double getDamage(int level) {
        return damage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getRecoilDamage(int level) {
        return recoilDamage + ((level - 1) * recoilDamageIncreasePerLevel);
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
        return SkillType.AXE;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        damage = getConfig("damage", 5.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        baseDuration = getConfig("baseDuration", 1.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        slownessStrength = getConfig("slownessStrength", 4, Integer.class);
        recoilDamage = getConfig("recoilDamage", 0.0, Double.class);
        recoilDamageIncreasePerLevel = getConfig("recoilDamageIncreasePerLevel", 0.0, Double.class);
        velocityStrength = getConfig("velocityStrength", 1.5, Double.class);
        fallDamageLimit = getConfig("fallDamageLimit", 4.0, Double.class);
    }
}
