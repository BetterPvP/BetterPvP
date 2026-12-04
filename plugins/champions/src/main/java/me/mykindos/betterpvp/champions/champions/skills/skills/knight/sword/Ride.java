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
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;


/**
 * Ride: its config and description. What it does is {@link RideInteraction}.
 */
@Singleton
@SkillTags(SkillTag.MOVEMENT)
public class Ride extends Skill implements CooldownSkill {

    @Getter
    private double lifespan;

    @Inject
    Ride(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Ride";
    }

    @Override
    public Component[] getDescription(int level) {
        Component lifespan = Component.text(
                UtilFormat.formatNumber(this.lifespan + (level - 1), 1, true),
                NamedTextColor.YELLOW
        );
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.ride.description",
                lifespan,
                cooldown
        );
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
    public double getBaseCooldown(int level) {
        return (cooldown - level);
    }

    @Override
    public void loadSkillConfig() {
        lifespan = getConfig("lifespan", 2.0, Double.class);
    }

}