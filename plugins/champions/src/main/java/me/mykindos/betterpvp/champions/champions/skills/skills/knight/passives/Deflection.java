package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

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
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.OptionalDouble;


/**
 * Deflection: its config and description. What it does is {@link DeflectionInteraction}.
 */
@Singleton
@SkillTags(SkillTag.DEFENSIVE)
public class Deflection extends Skill implements PassiveSkill {

    private double timeBetweenCharges;
    private double timeBetweenChargesDecreasePerLevel;
    private double timeOutOfCombat;
    private double timeOutOfCombatDecreasePerLevel;
    private int baseCharges;
    private int chargesIncreasePerLevel;
    private double baseDamageReduction;
    private double damageReductionIncreasePerLevel;

    private final ActorStateStore state;

    @Inject
    Deflection(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    @Override
    public OptionalDouble getChargeWait(Player player) {
        // Charges only build out of combat, so without one there is no telling how long it takes.
        return OptionalDouble.of(state.get(player.getUniqueId(), DeflectionInteraction.CHARGES).orElse(0) > 0 ? 0 : 1);
    }

    @Override
    public String getName() {
        return "Deflection";
    }

    @Override
    public Component[] getDescription(int level) {
        Component timeBetween = getValueComponent(this::getTimeBetweenCharges, level);
        Component maxCharges = Component.text(
                String.valueOf(getMaxCharges(level)),
                NamedTextColor.YELLOW
        );
        Component timeOutOfCombat = getValueComponent(this::getTimeOutOfCombat, level);
        Component reduction = getValueComponent(this::getDamageReductionPerCharge, level);
        return Translations.componentLines(
                "champions.skill.knight.deflection.description",
                timeBetween,
                maxCharges,
                timeOutOfCombat,
                reduction
        );
    }

    public int getMaxCharges(int level) {
        return baseCharges + ((level - 1) * chargesIncreasePerLevel);
    }

    public double getTimeBetweenCharges(int level) {
        return timeBetweenCharges - ((level - 1) * timeBetweenChargesDecreasePerLevel);
    }

    public double getDamageReductionPerCharge(int level) {
        return baseDamageReduction + ((level - 1) * damageReductionIncreasePerLevel);
    }

    public double getTimeOutOfCombat(int level) {
        return timeOutOfCombat - ((level - 1) * timeOutOfCombatDecreasePerLevel);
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
    public boolean enabledInSpectator() {
        return true;
    }

    @Override
    public void loadSkillConfig() {
        timeBetweenCharges = getConfig("timeBetweenCharges", 2.0, Double.class);
        timeBetweenChargesDecreasePerLevel = getConfig("timeBetweenChargesDecreasePerLevel", 0.0, Double.class);
        timeOutOfCombat = getConfig("timeOutOfCombat", 2.0, Double.class);
        timeOutOfCombatDecreasePerLevel = getConfig("timeOutOfCombatDecreasePerLevel", 0.0, Double.class);
        baseCharges = getConfig("baseCharges", 1, Integer.class);
        chargesIncreasePerLevel = getConfig("chargesIncreasePerLevel", 1, Integer.class);
        baseDamageReduction = getConfig("baseDamageReduction", 1.0, Double.class);
        damageReductionIncreasePerLevel = getConfig("damageReductionIncreasePerLevel", 0.0, Double.class);
    }

}
