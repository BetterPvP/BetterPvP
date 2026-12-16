package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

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
 * Flesh Hook: its config, description and charge bar. What it does is {@link FleshHookInteraction}; the charge bar
 * reads the running charge from there.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.CROWD_CONTROL, SkillTag.DAMAGE})
public class FleshHook extends Skill implements CooldownSkill, ChargedSkill {

    private final RunningSkills running;
    private final DisplayObject<Component> actionBarComponent;

    private double damage;
    private double damageIncreasePerLevel;

    @Inject
    FleshHook(Champions champions, ChampionsManager championsManager, RunningSkills running) {
        super(champions, championsManager);
        this.running = running;
        this.actionBarComponent = ChargeData.getActionBar(this, running);
    }

    @Override
    public String getName() {
        return "Flesh Hook";
    }

    @Override
    public Component[] getDescription(int level) {
        Component charge = getValueComponent(SkillStat.CHARGE_RATE, this::getChargePerSecond, level, 100, 0, "%");
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.brute.flesh-hook.description",
                charge,
                damage,
                cooldown
        );
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    public double getDamage(int level) {
        return (damage + (damageIncreasePerLevel * (level - 1)));
    }

    /**
     * @return how much of the charge fills per second, from 0 to 1
     */
    public double getChargePerSecond(int level) {
        return baseCharge + chargeIncreasePerLevel * (level - 1);
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        return (cooldown - (cooldownDecreasePerLevel * (level - 1)));
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        final Player player = gamer.getPlayer();
        return player != null && running.charge(player, this) == null && isHolding(player);
    }

    /**
     * The cooldown starts once the hook has landed or run out, when the execution ends.
     */
    @Override
    public boolean isDelayedSkill() {
        return true;
    }

    @Override
    public void loadSkillConfig() {
        damage = getConfig("damage", 5.0, Number.class).doubleValue();
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Number.class).doubleValue();
    }
}
