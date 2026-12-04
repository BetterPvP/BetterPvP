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
 * Gravebind: its config and description. What it does is {@link GravebindInteraction}.
 */
@Singleton
@SkillTags({SkillTag.CROWD_CONTROL, SkillTag.AREA, SkillTag.DEBUFF})
public class Gravebind extends Skill implements CooldownSkill, ToggledSkill {

    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseDuration;
    private double durationIncreasePerLevel;
    private double telegraphDuration;
    private double caughtSpikeRadius;
    private int fieldSpikes;
    private int caughtSpikes;

    @Inject
    Gravebind(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Gravebind";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level, 1);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level, 2);
        Component telegraph = getValueComponent(lvl -> telegraphDuration, level, 2);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.warlock.gravebind.description", radius, telegraph, duration, cooldown);
    }

    public double getRadius(int level) {
        return baseRadius + (level - 1) * radiusIncreasePerLevel;
    }

    public double getDuration(int level) {
        return baseDuration + (level - 1) * durationIncreasePerLevel;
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

    double getTelegraphDuration() {
        return telegraphDuration;
    }

    double getCaughtSpikeRadius() {
        return caughtSpikeRadius;
    }

    int getFieldSpikes() {
        return fieldSpikes;
    }

    int getCaughtSpikes() {
        return caughtSpikes;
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
        baseRadius = getConfig("baseRadius", 6.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.5, Double.class);
        baseDuration = getConfig("baseDuration", 1.5, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.25, Double.class);
        telegraphDuration = getConfig("telegraphDuration", 0.6, Double.class);
        caughtSpikeRadius = getConfig("caughtSpikeRadius", 1.3, Double.class);
        fieldSpikes = getConfig("fieldSpikes", 26, Integer.class);
        caughtSpikes = getConfig("caughtSpikes", 8, Integer.class);
    }
}
