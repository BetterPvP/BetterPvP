package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;


/**
 * Blood Compass: its config and description. What it does is {@link BloodCompassInteraction}.
 */
@Singleton
@SkillTags(SkillTag.DEBUFF)
public class BloodCompass extends Skill implements CooldownSkill, ToggledSkill {

    private int numLines;
    private double maxDistance;
    private int effectDuration;
    private int numPoints;
    private double escapeRadius;
    private double escapeRadiusIncreasePerLevel;
    private double maxDistanceIncreasePerLevel;
    private int effectDurationIncreasePerLevel;

    @Inject
    BloodCompass(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Blood Compass";
    }

    @Override
    public Component[] getDescription(int level) {
        Component numLines = getValueComponent(this::getFinalNumLines, level);
        Component maxDistance = getValueComponent(this::getMaxDistance, level);
        Component effectDuration = getValueComponent(this::getEffectDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.warlock.blood-compass.description", numLines, maxDistance, effectDuration, cooldown);
    }

    public int getFinalNumLines(int level) {
        return (numLines + (level - 1));
    }

    public int getEffectDuration(int level){
        return effectDuration + level * effectDurationIncreasePerLevel;
    }

    public double getMaxDistance(int level) {
        return maxDistance;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    double getSearchRadius() {
        return maxDistance + maxDistanceIncreasePerLevel;
    }

    double getEscapeRadius() {
        return escapeRadius + escapeRadiusIncreasePerLevel;
    }

    int getNumPoints() {
        return numPoints;
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        Player player = gamer.getPlayer();
        return player != null && (SkillWeapons.isHolding(player, SkillType.AXE) || SkillWeapons.isHolding(player, SkillType.SWORD));
    }

    @Override
    public int getPriority() {
        return 1001;
    }

    @Override
    public void loadSkillConfig() {
        numLines = getConfig("numLines", 1, Integer.class);
        maxDistance = getConfig("maxDistance", 64.0, Double.class);
        effectDuration = getConfig("effectDuration", 6, Integer.class);
        numPoints = getConfig("numPoints", 30, Integer.class);
        escapeRadius = getConfig("escapeRadius", 8.0, Double.class);
        effectDurationIncreasePerLevel = getConfig("effectDurationIncreasePerLevel", 1, Integer.class);
        maxDistanceIncreasePerLevel = getConfig("maxDistanceIncreasePerLevel", 0.0, Double.class);
        escapeRadiusIncreasePerLevel = getConfig("escapeRadiusIncreasePerLevel", 0.0, Double.class);
    }
}
