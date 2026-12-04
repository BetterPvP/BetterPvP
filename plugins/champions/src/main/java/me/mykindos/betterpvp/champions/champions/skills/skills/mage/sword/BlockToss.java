package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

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
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Block Toss, a charge on right click with a sword: a boulder of the ground under the mage grows while they hold it,
 * and on letting go it is thrown, faster and harder the more it was charged, bursting on the first enemy or block it
 * meets. Its behaviour is {@link BlockTossInteraction}; this class holds its config, description and charge bar. The
 * cooldown waits until the boulder has landed.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DAMAGE, SkillTag.AREA})
public class BlockToss extends Skill implements ChargedSkill, CooldownSkill {

    private final RunningSkills running;
    private final DisplayObject<Component> actionBarComponent;

    private double baseDamage;
    private double damageIncreasePerLevel;
    @Getter
    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseSpeed;
    private double speedIncreasePerLevel;
    @Getter
    private double size;
    private double sizePerLevel;
    @Getter
    private double hitBoxSize;

    @Inject
    BlockToss(Champions champions, ChampionsManager championsManager, RunningSkills running) {
        super(champions, championsManager);
        this.running = running;
        this.actionBarComponent = ChargeData.getActionBar(this, running);
    }

    @Override
    public String getName() {
        return "Block Toss";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component charge = getValueComponent(this::getChargePerSecond, level, 100, 2, "%");
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.mage.block-toss.description",
                damage,
                charge,
                cooldown
        );
    }

    /**
     * @return how much of a full charge one second of holding gives
     */
    public double getChargePerSecond(int level) {
        return baseCharge + chargeIncreasePerLevel * (level - 1);
    }

    public double getRadius(int level) {
        return baseRadius + radiusIncreasePerLevel * (level - 1);
    }

    public double getDamage(int level) {
        return baseDamage + (level - 1) * damageIncreasePerLevel;
    }

    public double getSpeed(int level) {
        return baseSpeed + (level - 1) * speedIncreasePerLevel;
    }

    public double getSize(int level) {
        return level * sizePerLevel;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1d) * cooldownDecreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        final Player player = gamer.getPlayer();
        return player != null && running.charge(player, this) == null && isHolding(player);
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 4.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 2.0, Double.class);
        baseRadius = getConfig("baseRadius", 3.0, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        baseSpeed = getConfig("baseSpeed", 1.4, Double.class);
        speedIncreasePerLevel = getConfig("speedIncreasePerLevel", 0.1, Double.class);
        size = getConfig("size", 0.6, Double.class);
        sizePerLevel = getConfig("sizePerLevel", 0.2, Double.class);
        hitBoxSize = getConfig("hitBoxSize", 1.0, Double.class);
    }

    @Override
    public boolean isDelayedSkill() {
        return true;
    }
}
