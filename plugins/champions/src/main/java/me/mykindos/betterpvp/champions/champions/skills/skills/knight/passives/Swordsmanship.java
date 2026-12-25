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
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.OptionalDouble;


/**
 * Swordsmanship: its config and description. What it does is {@link SwordsmanshipInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Swordsmanship extends Skill implements PassiveSkill {

    private double timeBetweenCharges;
    private double timeBetweenChargesDecreasePerLevel;
    private double timeOutOfCombat;
    private double timeOutOfCombatDecreasePerLevel;
    private double baseDamagePerCharge;
    private double damageIncreasePerLevel;

    private final ActorStateStore state;

    @Inject
    Swordsmanship(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    @Override
    public OptionalDouble getChargeWait(Player player) {
        // Charges only build out of combat, so without one there is no telling how long it takes.
        return OptionalDouble.of(state.get(player.getUniqueId(), SwordsmanshipInteraction.CHARGES).orElse(0) > 0 ? 0 : 1);
    }

    @Override
    public String getName() {
        return "Swordsmanship";
    }

    @Override
    public Component[] getDescription(int level) {
        Component timeBetween = getValueComponent(this::getTimeBetweenCharges, level);
        Component maxCharges = Component.text(
                String.valueOf(getMaxCharges(level)),
                NamedTextColor.YELLOW
        );
        Component timeOutOfCombat = getValueComponent(this::getTimeOutOfCombat, level);
        Component damagePerCharge = Component.text(
                UtilFormat.formatNumber(getDamage(1, level), 1, true),
                NamedTextColor.YELLOW
        );
        return Translations.componentLines(
                "champions.skill.knight.swordsmanship.description",
                timeBetween,
                maxCharges,
                timeOutOfCombat,
                damagePerCharge
        );
    }

    public double getDamage(int charge, int level) {
        return (baseDamagePerCharge + ((level - 1) * damageIncreasePerLevel)) * charge;
    }

    public double getTimeOutOfCombat(int level) {
        return timeOutOfCombat - ((level - 1) * timeOutOfCombatDecreasePerLevel);
    }

    public double getTimeBetweenCharges(int level) {
        return timeBetweenCharges;
    }

    public int getMaxCharges(int level) {
        return level;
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
        timeOutOfCombat = getConfig("timeOutOfCombat", 2.5, Double.class);
        timeOutOfCombatDecreasePerLevel = getConfig("timeOutOfCombatDecreasePerLevel", 0d, Double.class);
        baseDamagePerCharge = getConfig("baseDamagePerCharge", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
    }

}
