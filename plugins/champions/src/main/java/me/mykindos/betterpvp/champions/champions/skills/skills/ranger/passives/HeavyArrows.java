package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Heavy Arrows: its config, description and charge display. What it does is {@link HeavyArrowsInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.MOVEMENT})
public class HeavyArrows extends Skill implements PassiveSkill, EnergySkill, ChargedSkill {

    private final DisplayObject<Component> actionBarComponent;

    private double baseMaxDamage;
    private double maxDamageIncreasePerLevel;
    private double baseArrowSpeed;
    private double arrowSpeedIncreasePerLevel;
    private double baseMaxArrowSpeed;
    private double maxArrowSpeedIncreasePerLevel;
    private double basePushBack;
    private double pushBackIncreasePerLevel;

    @Inject
    HeavyArrows(Champions champions, ChampionsManager championsManager, RunningSkills running) {
        super(champions, championsManager);
        this.actionBarComponent = ChargeData.getActionBar(this, running);
    }

    @Override
    public String getName() {
        return "Heavy Arrows";
    }

    @Override
    public Component[] getDescription(int level) {
        Component arrowSpeed = getValueComponent(this::getArrowSpeed, level, 100, 0).append(Component.text("%"));
        Component chargePerSecond = getValueComponent(SkillStat.CHARGE_RATE, this::getChargePerSecond, level, 100, 0).append(Component.text("%"));
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component maxArrowSpeed = getValueComponent(this::getMaxArrowSpeed, level, 100, 0).append(Component.text("%"));
        Component maxDamage = getValueComponent(SkillStat.DAMAGE, this::getMaxDamage, level);
        return Translations.componentLines("champions.skill.ranger.heavy-arrows.description", arrowSpeed, chargePerSecond, energy, maxArrowSpeed, maxDamage);
    }

    public double getMaxDamage(int level) {
        return baseMaxDamage + (maxDamageIncreasePerLevel * (level - 1));
    }

    public double getArrowSpeed(int level) {
        return baseArrowSpeed + (arrowSpeedIncreasePerLevel * (level - 1));
    }

    public double getMaxArrowSpeed(int level) {
        return baseMaxArrowSpeed + (maxArrowSpeedIncreasePerLevel * (level - 1));
    }

    public double getPushBack(int level) {
        return basePushBack + (pushBackIncreasePerLevel * (level - 1));
    }

    public double getChargePerSecond(int level) {
        return baseCharge + chargeIncreasePerLevel * (level - 1);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public boolean isHolding(Player player) {
        return hasSkill(player) && UtilItem.isRanged(player.getInventory().getItemInMainHand());
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(901, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    @Override
    public float getBaseEnergy(int level) {
        return (float) (energy - (energyDecreasePerLevel * (level - 1)));
    }

    @Override
    public void loadSkillConfig() {
        baseMaxDamage = getConfig("baseMaxDamage", 2.0, Number.class).doubleValue();
        maxDamageIncreasePerLevel = getConfig("maxDamageIncreasePerLevel", 0.5, Number.class).doubleValue();
        baseArrowSpeed = getConfig("baseArrowSpeed", 0.80, Number.class).doubleValue();
        arrowSpeedIncreasePerLevel = getConfig("arrowSpeedIncreasePerLevel", 0.0, Number.class).doubleValue();
        baseMaxArrowSpeed = getConfig("baseMaxArrowSpeed", 1.0, Number.class).doubleValue();
        maxArrowSpeedIncreasePerLevel = getConfig("maxArrowSpeedIncreasePerLevel", 0.0, Number.class).doubleValue();
        basePushBack = getConfig("basePushBack", 1.0, Double.class);
        pushBackIncreasePerLevel = getConfig("pushBackIncreasePerLevel", 0.0, Double.class);
    }
}
