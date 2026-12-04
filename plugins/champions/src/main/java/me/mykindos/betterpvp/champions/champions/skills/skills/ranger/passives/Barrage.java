package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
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
 * Barrage: its config, description and charge display. What it does is {@link BarrageInteraction}.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Barrage extends Skill implements PassiveSkill, ChargedSkill {

    private final DisplayObject<Component> actionBarComponent;
    private double arrowDamage;
    private int numArrowsIncreasePerLevel;
    private int numArrows;
    private double arrowDamageIncreasePerLevel;
    @Getter
    private double spread;

    @Inject
    Barrage(Champions champions, ChampionsManager championsManager, RunningSkills running) {
        super(champions, championsManager);
        this.actionBarComponent = ChargeData.getActionBar(this, running);
    }

    @Override
    public String getName() {
        return "Barrage";
    }

    @Override
    public Component[] getDescription(int level) {
        Component chargePerSecond = getValueComponent(SkillStat.CHARGE_RATE, this::getChargePerSecond, level, 100, 0).append(Component.text("%"));
        Component numArrows = getValueComponent(this::getNumArrows, level, 0);
        Component arrowDamage = getValueComponent(SkillStat.DAMAGE, this::getArrowDamage, level);
        return Translations.componentLines("champions.skill.ranger.barrage.description", chargePerSecond, numArrows, arrowDamage);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    public int getNumArrows(int level) {
        return numArrows + ((level - 1) * numArrowsIncreasePerLevel);
    }

    public double getArrowDamage(int level) {
        return arrowDamage + ((level - 1) * arrowDamageIncreasePerLevel);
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
    public boolean displayWhenUsed() {
        return false;
    }

    @Override
    public void loadSkillConfig() {
        arrowDamage = getConfig("arrowDamage", 1.0, Double.class);
        numArrows = getConfig("numArrows", 3, Integer.class);
        numArrowsIncreasePerLevel = getConfig("numArrowsIncreasePerLevel", 3, Integer.class);
        arrowDamageIncreasePerLevel = getConfig("arrowDamageIncreasePerLevel", 0.0, Double.class);
        spread = getConfig("spread", 3.0, Double.class);
    }
}
