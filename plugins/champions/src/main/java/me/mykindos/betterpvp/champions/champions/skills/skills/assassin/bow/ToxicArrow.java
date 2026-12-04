package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DEBUFF})
public class ToxicArrow extends Skill implements PreparedArrowSkill {

    private double baseDuration;

    private double durationIncreasePerLevel;

    private int poisonStrength;

    @Inject
    ToxicArrow(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Toxic Arrow";
    }

    @Override
    public Component[] getDescription(int level) {
        Component poison = Translations.component("champions.skill.effect.poison",
                Component.text(UtilFormat.getRomanNumeral(poisonStrength))).color(NamedTextColor.WHITE);
        Component duration = getValueComponent(this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component[] components = Translations.componentLines(
                "champions.skill.assassin.toxic-arrow.description",
                poison,
                duration,
                cooldown
        );
        Component poisonDetail = Translations.component("champions.skill.effect.poison",
                Component.text(UtilFormat.getRomanNumeral(poisonStrength))).color(NamedTextColor.WHITE);
        Component[] detail = Translations.componentLines(
                "champions.skill.effect.poison.detail",
                poisonDetail,
                Component.text(String.valueOf(poisonStrength * 2), NamedTextColor.GREEN),
                Component.text("0.9", NamedTextColor.YELLOW)
        );
        Component[] result = new Component[components.length + 1 + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        result[components.length] = Component.empty();
        System.arraycopy(detail, 0, result, components.length + 1, detail.length);
        return result;
    }

    public double getDuration(int level) {
        return (baseDuration + (level - 1) * durationIncreasePerLevel);
    }

    int getPoisonStrength() {
        return poisonStrength;
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.BOW;
    }

    @Override
    public double getBaseCooldown(int level) {

        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    public void loadSkillConfig(){
        baseDuration = getConfig("baseDuration", 4.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        poisonStrength = getConfig("poisonStrength", 2, Integer.class);
    }
}
