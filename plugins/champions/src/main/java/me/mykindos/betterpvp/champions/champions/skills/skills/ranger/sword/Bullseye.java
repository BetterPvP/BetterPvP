package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.data.BullsEyeData;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

import java.util.Objects;

/**
 * Bulls Eye: its config and description. What it does is {@link BullseyeInteraction}. A player's focus is kept in
 * the actor scope from the click until their arrow hits the focused target.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Bullseye extends Skill implements CooldownSkill, ChannelledSkill {

    /** The player's focus, from the click until their arrow hits the target. */
    static final ActorKey<BullsEyeData> FOCUS = ActorKey.keptOnDeath("bullseye:focus");

    private final ActorStateStore state;

    private double baseCurveDistance;

    private double bonusCurveDistanceIncreasePerLevel;

    private double baseBonusDamage;

    private double baseBonusDamageIncreasePerLevel;

    private double bonusCurveDistance;


    @Inject
    Bullseye(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    @Override
    public String getName() {
        return "Bulls Eye";
    }

    @Override
    public Component[] getDescription(int level) {
        Component curveDistance = getValueComponent(this::getCurveDistance, level);
        Component bonusDamage = getValueComponent(SkillStat.DAMAGE, this::getBonusDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.ranger.bullseye.description", curveDistance, bonusDamage, cooldown);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    public double getCurveDistance(int level) {
        return baseCurveDistance + ((level - 1) * bonusCurveDistanceIncreasePerLevel);
    }

    public double getBonusDamage(int level) {
        return baseBonusDamage + ((level - 1) * baseBonusDamageIncreasePerLevel);
    }

    public double getBonusCurveDistance(int level) {
        return bonusCurveDistance;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        return state.get(Objects.requireNonNull(gamer.getPlayer()).getUniqueId(), FOCUS).isEmpty() && isHolding(gamer.getPlayer());
    }

    @Override
    public void loadSkillConfig() {
        bonusCurveDistance = getConfig("bonusCurveDistance", 2.5, Double.class);
        bonusCurveDistanceIncreasePerLevel = getConfig("bonusCurveDistanceIncreasePerLevel", 0.5, Double.class);

        baseBonusDamage = getConfig("baseBonusDamage", 2.0, Double.class);
        baseBonusDamageIncreasePerLevel = getConfig("baseBonusDamageIncreasePerLevel", 1.0, Double.class);

        baseCurveDistance = getConfig("baseCurveDistance", 0.5, Double.class);
    }
}
