package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;


@Singleton
@SkillTags({SkillTag.AREA, SkillTag.BUFF, SkillTag.DEFENSIVE, SkillTag.TEAM})
/**
 * Rally: its config and description. What it does is {@link RallyInteraction}, on a weapon drop. It was a
 * {@code CooldownToggleSkill}; it keeps that cooldown's action bar and priority.
 */
@Getter
public class Rally extends Skill implements CooldownSkill, ToggledSkill {

    private double baseDuration;
    private double durationIncreasePerLevel;
    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double pulseInterval;
    private int resistanceStrength;
    private int emergeTicks;

    @Inject
    Rally(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Rally";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component radius = getValueComponent(this::getRadius, level, 1);
        Component resistance = Translations.component("champions.skill.effect.resistance",
                Component.text(UtilFormat.getRomanNumeral(resistanceStrength))).color(NamedTextColor.WHITE);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.knight.rally.description", duration, radius, resistance, cooldown);
    }

    public double getDuration(int level) {
        return baseDuration + (level - 1) * durationIncreasePerLevel;
    }

    public double getRadius(int level) {
        return baseRadius + (level - 1) * radiusIncreasePerLevel;
    }

    /** Shown on the action bar while a sword or axe is held, as a {@code CooldownToggleSkill}'s cooldown is. */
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
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 8.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        baseRadius = getConfig("baseRadius", 6.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.5, Double.class);
        pulseInterval = getConfig("pulseInterval", 1.5, Double.class);
        resistanceStrength = getConfig("resistanceStrength", 1, Integer.class);
        emergeTicks = getConfig("emergeTicks", 3, Integer.class);
    }
}
