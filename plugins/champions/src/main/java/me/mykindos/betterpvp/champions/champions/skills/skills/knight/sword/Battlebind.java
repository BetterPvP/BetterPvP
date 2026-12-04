package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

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
import net.kyori.adventure.text.Component;


/**
 * Battlebind: its config and description. What it does is {@link BattlebindInteraction}.
 */
@Singleton
@Getter
@SkillTags({SkillTag.PROJECTILE, SkillTag.CROWD_CONTROL, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Battlebind extends Skill implements CooldownSkill {

    private double baseDamage;
    private double damagePerLevel;
    private double baseBindDuration;
    private double bindDurationPerLevel;
    private double airDuration;
    private double hitboxSize;
    private double speed;

    @Inject
    Battlebind(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Battlebind";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component bindDuration = getValueComponent(this::getBindDuration, level, 1);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.battlebind.description",
                damage,
                bindDuration,
                cooldown
        );
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    public double getDamage(int level) {
        return baseDamage + (damagePerLevel * (level - 1));
    }

    public double getBindDuration(int level) {
        return baseBindDuration + (bindDurationPerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 4.0, Double.class);
        damagePerLevel = getConfig("damagePerLevel", 0.5, Double.class);
        speed = getConfig("speed", 2.0, Double.class);
        airDuration = getConfig("airDuration", 1.0, Double.class);
        baseBindDuration = getConfig("baseBindDuration", 1.5, Double.class);
        bindDurationPerLevel = getConfig("bindDurationPerLevel", 0.25, Double.class);
        hitboxSize = getConfig("hitboxSize", 0.6, Double.class);
    }
}
