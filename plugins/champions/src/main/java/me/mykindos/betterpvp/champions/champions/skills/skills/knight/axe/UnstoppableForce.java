package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import lombok.AccessLevel;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;


/**
 * Unstoppable Force: hold right click with an axe to charge forward, knocking enemies aside. It runs as
 * {@link UnstoppableForceInteraction}; this class holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.CROWD_CONTROL, SkillTag.MOVEMENT, SkillTag.OFFENSIVE})
public class UnstoppableForce extends Skill implements ChannelledSkill, EnergyChannelSkill {

    /** The step height modifier that lets a charging knight walk up full blocks. */
    @Getter(AccessLevel.PACKAGE)
    private final NamespacedKey stepHeightKey;

    private double baseDamage;
    private double damageIncreasePerLevel;
    @Getter(AccessLevel.PACKAGE)
    private double hitboxExpansion;

    @Inject
    UnstoppableForce(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
        this.stepHeightKey = new NamespacedKey(champions, "unstoppable_force_step_height");
    }

    @Override
    public String getName() {
        return "Unstoppable Force";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.unstoppable-force.description",
                damage,
                energy,
                cooldown
        );
    }

    public double getDamage(int level) {
        return baseDamage + (damageIncreasePerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    public double getCooldown(int level) {
        return Math.max(0.1, cooldown - ((level - 1) * cooldownDecreasePerLevel));
    }

    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 4.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        cooldown = getConfig("cooldown", 15.0, Double.class);
        cooldownDecreasePerLevel = getConfig("cooldownDecreasePerLevel", 1.0, Double.class);
        energy = getConfig("energy", 55, Integer.class);
        energyDecreasePerLevel = getConfig("energyDecreasePerLevel", 1.0, Double.class);
        hitboxExpansion = getConfig("hitboxExpansion", 0.3, Double.class);
    }
}
