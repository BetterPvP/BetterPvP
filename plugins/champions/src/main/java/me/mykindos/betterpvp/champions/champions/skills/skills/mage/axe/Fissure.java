package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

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
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Openable;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;

/**
 * Fissure, on right click with an axe while on the ground: a crack runs ahead of the mage, raising blocks that slow
 * and stop jumps, and hurting each enemy it reaches more the further it has run. Its behaviour is
 * {@link FissureInteraction}; this class holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.DEBUFF, SkillTag.OFFENSIVE, SkillTag.WORLD})
public class Fissure extends Skill implements CooldownSkill {

    private int fissureDistance;
    private int fissureDistanceIncreasePerLevel;
    @Getter
    private double fissureExpireDuration;
    private double damagePerBlock;
    private double damagePerBlockIncreasePerLevel;
    private double effectDuration;
    private double effectDurationIncreasePerLevel;
    @Getter
    private int slownessLevel;
    private List<String> forbiddenBlockTypes;


    @Inject
    Fissure(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Fissure";
    }

    @Override
    public Component[] getDescription(int level) {
        Component slowDuration = getValueComponent(SkillStat.DURATION, this::getSlowDuration, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slowness = Translations.component("champions.skill.effect.slowness",
                Component.text("II")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.fissure.description", slowDuration, damage, cooldown, slowness);
    }

    public double getDamage(int blocksTraveled, int level) {
        return getDamage(level) * blocksTraveled;
    }

    public double getDamage(int level) {
        return (damagePerBlock + ((level - 1) * damagePerBlockIncreasePerLevel));
    }

    public double getSlowDuration(int level) {
        return effectDuration + ((level - 1) * effectDurationIncreasePerLevel);
    }

    public int getFissureDistance(int level) {
        return fissureDistance + ((level - 1) * fissureDistanceIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    public boolean isForbiddenBlockType(Block block) {
        if (block.getState() instanceof Container) {
            return true;
        }

        if (block.getBlockData() instanceof Openable || block.getBlockData() instanceof Directional || block.getBlockData() instanceof Ageable) {
            return true;
        }

        if (!BlockKinds.solid(block)) {
            return true;
        }

        return forbiddenBlockTypes.stream().anyMatch(material -> block.getType().name().toLowerCase().contains(material.toLowerCase()));

    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @SuppressWarnings("unchecked")
    @Override
    public void loadSkillConfig() {
        fissureDistance = getConfig("fissureDistance", 14, Integer.class);
        fissureDistanceIncreasePerLevel = getConfig("fissureDistanceIncreasePerLevel", 0, Integer.class);
        fissureExpireDuration = getConfig("fissureExpireDuration", 10.0, Double.class);
        damagePerBlock = getConfig("baseExtraDamagePerBlock", 0.6, Double.class);
        damagePerBlockIncreasePerLevel = getConfig("baseExtraDamagePerBlockIncreasePerLevel", 0.2, Double.class);
        effectDuration = getConfig("effectDuration", 1.0, Double.class);
        effectDurationIncreasePerLevel = getConfig("effectDurationIncreasePerLevel", 1.0, Double.class);
        slownessLevel = getConfig("slownessLevel", 2, Integer.class);

        var forbidden = List.of("TNT", "ENCHANTING_TABLE");
        forbiddenBlockTypes = getConfig("fissureForbiddenBlocks", forbidden, List.class);

    }

}
