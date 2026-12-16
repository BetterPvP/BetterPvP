package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import lombok.Getter;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;


/**
 * Immolate, toggled by dropping a weapon: while it is on, the mage burns, faster and stronger but more vulnerable,
 * immune to catching fire, and leaves a trail of flames that set enemies alight. Its behaviour is
 * {@link ImmolateInteraction}; this class holds its config, description and whether it is on.
 */
@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.FIRE})
public class Immolate extends MageToggle {

    private double baseFireTickDuration;
    private double fireTickDurationIncreasePerLevel;
    private double baseFireTrailDuration;
    private double fireTrailDurationIncreasePerLevel;
    @Getter
    private int speedStrength;
    @Getter
    private int strengthLevel;
    @Getter
    private int vulnerabilityStrength;

    @Inject
    Immolate(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager, state);
    }

    @Override
    protected @NotNull String onMessageKey() {
        return "champions.skill.mage.immolate.on";
    }

    /**
     * Takes away what burning gave the mage.
     */
    @Override
    protected void turnedOff(@NotNull Player player) {
        championsManager.getEffects().removeEffect(player, EffectTypes.VULNERABILITY, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.SPEED, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.FIRE_RESISTANCE, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.STRENGTH, getName());
    }

    @Override
    public String getName() {
        return "Immolate";
    }

    @Override
    public Component[] getDescription(int level) {
        Component fireTickDuration = getValueComponent(SkillStat.DURATION, this::getFireTickDuration, level);
        Component energyStartCost = getValueComponent(SkillStat.ENERGY, this::getEnergyStartCost, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component speedI = Translations.component("champions.skill.effect.speed",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component strengthI = Translations.component("champions.skill.effect.strength",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component vulnerabilityI = Translations.component("champions.skill.effect.vulnerability",
                Component.text("I")).color(NamedTextColor.WHITE);
        Component strength = Translations.component("champions.skill.effect.strength.name").color(NamedTextColor.WHITE);
        Component vulnerability = Translations.component("champions.skill.effect.vulnerability.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.immolate.description", fireTickDuration, energyStartCost, energy, speedI, strengthI, vulnerabilityI, strength, vulnerability);
    }

    public double getFireTickDuration(int level) {
        return baseFireTickDuration + ((level-1) * fireTickDurationIncreasePerLevel);
    }

    public double getFireTrailDuration(int level) {
        return baseFireTrailDuration + ((level-1) * fireTrailDurationIncreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseFireTickDuration = getConfig("baseFireTickDuration", 4.0, Double.class);
        fireTickDurationIncreasePerLevel = getConfig("fireTickDurationIncreasePerLevel", 0.0, Double.class);
        baseFireTrailDuration = getConfig("baseFireTrailDuration", 2.0, Double.class);
        fireTrailDurationIncreasePerLevel = getConfig("fireTrailDurationIncreasePerLevel", 0.0, Double.class);
        speedStrength = getConfig("speedStrength", 1, Integer.class);
        strengthLevel = getConfig("strengthLevel", 1, Integer.class);
        vulnerabilityStrength = getConfig("vulnerabilityStrength", 1, Integer.class);
    }
}
