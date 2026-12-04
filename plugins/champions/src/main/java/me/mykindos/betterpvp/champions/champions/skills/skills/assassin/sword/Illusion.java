package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Sends a running copy of the caster off in whatever direction they are looking, for as long as they keep their sword
 * raised. The cooldown starts when the illusion ends rather than when it is cast, so holding the channel out to its
 * full duration costs the caster the whole time twice over.
 * <p>
 * This class holds its config and description; what it does is {@link IllusionInteraction}. It was a
 * {@code ChannelSkill}; it is a {@link ChannelledSkill}, so it reads as a channel as before.
 */
@Singleton
@SkillTags({SkillTag.CROWD_CONTROL, SkillTag.DEBUFF, SkillTag.UTILITY})
public class Illusion extends Skill implements ChannelledSkill {

    private double baseDuration;
    private double durationIncreasePerLevel;
    private double speed;
    private double turnRate;
    private double health;
    private int slownessStrength;
    private double slownessRadius;
    private double slownessDuration;

    @Inject
    Illusion(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Illusion";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slowness = Translations.component("champions.skill.effect.slowness.name")
                .append(Component.text(" " + UtilFormat.getRomanNumeral(slownessStrength))).color(NamedTextColor.WHITE);
        Component vanish = Translations.component("champions.skill.effect.vanish.name").color(NamedTextColor.WHITE);
        Component[] components = Translations.componentLines(
                "champions.skill.assassin.illusion.description",
                duration,
                slowness,
                Component.text(String.valueOf(slownessDuration), NamedTextColor.GREEN),
                Component.text(String.valueOf(slownessRadius), NamedTextColor.GREEN),
                cooldown,
                vanish
        );
        Component[] detail = Translations.componentLines("champions.skill.effect.vanish.detail", vanish);
        Component[] result = new Component[components.length + 1 + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        result[components.length] = Component.empty();
        System.arraycopy(detail, 0, result, components.length + 1, detail.length);
        return result;
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    public double getCooldown(int level) {
        return Math.max(0.1, cooldown - ((level - 1) * cooldownDecreasePerLevel));
    }

    double getSpeed() {
        return speed;
    }

    double getTurnRate() {
        return turnRate;
    }

    double getHealth() {
        return health;
    }

    int getSlownessStrength() {
        return slownessStrength;
    }

    double getSlownessRadius() {
        return slownessRadius;
    }

    double getSlownessDuration() {
        return slownessDuration;
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 4.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        // Blocks per tick. A sprinting player on flat ground settles at 0.2806, or 5.612 blocks a second.
        speed = getConfig("speed", 0.2806, Double.class);
        turnRate = getConfig("turnRate", 16.0, Double.class);
        health = getConfig("health", 20.0, Double.class);
        slownessStrength = getConfig("slownessStrength", 2, Integer.class);
        slownessRadius = getConfig("slownessRadius", 4.0, Double.class);
        slownessDuration = getConfig("slownessDuration", 3.0, Double.class);
        cooldown = getConfig("cooldown", 18.0, Double.class);
        cooldownDecreasePerLevel = getConfig("cooldownDecreasePerLevel", 2.0, Double.class);
    }
}
