package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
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


/**
 * Hold Position: its config and description. What it does is {@link HoldPositionInteraction}, on a weapon drop. It
 * was a {@code CooldownToggleSkill}; it keeps that cooldown's action bar and priority.
 */
@Singleton
@SkillTags(SkillTag.BUFF)
public class HoldPosition extends Skill implements CooldownSkill, ToggledSkill {

    public double baseDuration;

    public double durationIncreasePerLevel;

    public int resistanceStrength;

    public int slownessStrength;

    @Inject
    HoldPosition(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Hold Position";
    }

    @Override
    public Component[] getDescription(int level) {
        Component resistance = Translations.component("champions.skill.effect.resistance",
                Component.text(UtilFormat.getRomanNumeral(resistanceStrength))).color(NamedTextColor.WHITE);
        Component slowness = Translations.component("champions.skill.effect.slowness",
                Component.text(UtilFormat.getRomanNumeral(slownessStrength))).color(NamedTextColor.WHITE);
        Component duration = getValueComponent(this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component[] components = Translations.componentLines(
                "champions.skill.knight.hold-position.description",
                resistance,
                slowness,
                duration,
                cooldown
        );
        Component resistanceDetail = Translations.component("champions.skill.effect.resistance",
                Component.text(UtilFormat.getRomanNumeral(resistanceStrength))).color(NamedTextColor.WHITE);
        Component[] detail = Translations.componentLines(
                "champions.skill.knight.hold-position.detail",
                resistanceDetail,
                Component.text((resistanceStrength * 20) + "%", NamedTextColor.YELLOW)
        );
        Component[] result = new Component[components.length + 1 + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        result[components.length] = Component.empty();
        System.arraycopy(detail, 0, result, components.length + 1, detail.length);
        return result;
    }

    public double getDuration(int level) {
        return baseDuration + (level - 1) * durationIncreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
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

    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 4.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        slownessStrength = getConfig("slownessStrength", 3, Integer.class);
        resistanceStrength = getConfig("resistanceStrength", 2, Integer.class);
    }
}