package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;


import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;


/**
 * Silencing Strikes: its config and description. What it does is {@link SilencingStrikesInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class SilencingStrikes extends Skill implements PassiveSkill {

    @Inject
    SilencingStrikes(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    private int hitsNeeded;
    private double timeSpan;

    private double baseDuration;

    private double durationIncreasePerLevel;

    @Override
    public String getName() {
        return "Silencing Strikes";
    }

    @Override
    public Component[] getDescription(int level) {
        Component hits = getValueComponent(this::getHitsNeeded, level, 0);
        Component time = getValueComponent(this::getTimeSpan, level);
        Component duration = getValueComponent(this::getDuration, level);
        Component silence = Translations.component("champions.skill.effect.silence.name").color(NamedTextColor.WHITE);
        Component[] components = Translations.componentLines(
                "champions.skill.assassin.silencing-strikes.description",
                hits,
                time,
                duration,
                silence
        );
        Component silenceDetail = Translations.component("champions.skill.effect.silence.name").color(NamedTextColor.WHITE);
        Component[] detail = Translations.componentLines("champions.skill.effect.silence.detail", silenceDetail);
        Component[] result = new Component[components.length + 1 + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        result[components.length] = Component.empty();
        System.arraycopy(detail, 0, result, components.length + 1, detail.length);
        return result;
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    public int getHitsNeeded(int level) {
        return hitsNeeded;
    }

    public double getTimeSpan(int level) {
        return timeSpan;
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }


    @Override
    public void loadSkillConfig() {
        hitsNeeded = getConfig("hitsNeeded", 3, Integer.class);
        timeSpan = getConfig("timeSpan", 0.8, Double.class);
        baseDuration = getConfig("baseDuration", 0.8, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.4, Double.class);
    }
}
