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
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.core.locale.Translations;


/**
 * Shield Smash: its config and description. What it does is {@link ShieldSmashInteraction}.
 */
@Singleton
@SkillTags(SkillTag.CROWD_CONTROL)
public class ShieldSmash extends Skill implements CooldownSkill {

    private double multiplier;
    private double multiplierPerLevel;
    private double entityKickbackMultiplier;
    private double entityKickbackMultiplierPerLevel;
    private double blockKickbackMultiplier;
    private double blockKickbackMultiplierPerLevel;
    @Getter
    private double range;
    @Getter
    private double fov;

    @Inject
    ShieldSmash(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Shield Smash";
    }

    @Override
    public Component[] getDescription(int level) {
        Component knockback = getValueComponent(this::getKnockbackMultiplier, level, 100, 0, "%");
        Component cooldownComp = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.shield-smash.description",
                knockback,
                cooldownComp
        );
    }

    public double getBlockKickbackMultiplier(int level) {
        return blockKickbackMultiplier + (blockKickbackMultiplierPerLevel * (level - 1));
    }

    public double getEntityKickbackMultiplier(int level) {
        return entityKickbackMultiplier + (entityKickbackMultiplierPerLevel * (level - 1));
    }

    public double getKnockbackMultiplier(int level) {
        return multiplier + (multiplierPerLevel * (level - 1));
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
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        multiplier = getConfig("multiplier", 1.6, Double.class);
        multiplierPerLevel = getConfig("multiplierPerLevel", 0.2, Double.class);
        entityKickbackMultiplier = getConfig("entityKickbackMultiplier", 0.7, Double.class);
        entityKickbackMultiplierPerLevel = getConfig("entityKickbackMultiplierPerLevel", 0.2, Double.class);
        blockKickbackMultiplier = getConfig("blockKickbackMultiplier", 2.0, Double.class);
        blockKickbackMultiplierPerLevel = getConfig("blockKickbackMultiplierPerLevel", 0.5, Double.class);
        range = getConfig("range", 3.0, Double.class);
        fov = getConfig("fov", 90.0, Double.class);
    }
}