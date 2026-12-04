package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;


/**
 * Void, toggled by dropping a weapon: while it is on, the mage is invisible, slow and can't jump, and hits on them
 * deal less damage and no knockback but drain their energy. Its behaviour is {@link VoidInteraction}; this class holds
 * its config, description and whether it is on.
 */
@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.DEFENSIVE})
public class Void extends MageToggle {

    public double baseDamageReduction;
    public double damageReductionIncreasePerLevel;
    public double baseEnergyReduction;
    public double energyReductionDecreasePerLevel;
    public int slownessStrength;

    @Inject
    Void(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager, state);
    }

    @Override
    protected @NotNull String onMessageKey() {
        return "champions.skill.mage.void.on";
    }

    /**
     * Takes away what the void gave the mage.
     */
    @Override
    protected void turnedOff(@NotNull Player player) {
        championsManager.getEffects().removeEffect(player, EffectTypes.INVISIBILITY, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.SLOWNESS, getName());
        championsManager.getEffects().removeEffect(player, EffectTypes.NO_JUMP, getName());
    }

    @Override
    public String getName() {
        return "Void";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damageReduction = getValueComponent(this::getDamageReduction, level);
        Component energyReduction = getValueComponent(this::getEnergyReduction, level);
        Component energyStartCost = getValueComponent(SkillStat.ENERGY, this::getEnergyStartCost, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component slownessIII = Translations.component("champions.skill.effect.slowness",
                Component.text("III")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.void.description", damageReduction, energyReduction, energyStartCost, energy, slownessIII);
    }

    public double getDamageReduction(int level) {
        return baseDamageReduction + ((level - 1) * damageReductionIncreasePerLevel);
    }

    public double getEnergyReduction(int level) {
        return baseEnergyReduction - ((level - 1) * energyReductionDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseDamageReduction = getConfig("baseDamageReduction", 2.0, Double.class);
        damageReductionIncreasePerLevel = getConfig("damageReductionIncreasePerLevel", 0.5, Double.class);

        baseEnergyReduction = getConfig("baseEnergyReduction", 2.5, Double.class);
        energyReductionDecreasePerLevel = getConfig("energyReductionDecreasePerLevel", 0.25, Double.class);

        slownessStrength = getConfig("slownessStrength", 3, Integer.class);
    }
}
