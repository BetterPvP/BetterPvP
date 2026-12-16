package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
import java.util.Objects;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Wolfs Pounce: its config, description and charge display. What it does is {@link WolfsPounceInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.MOVEMENT, SkillTag.OFFENSIVE})
public class WolfsPounce extends Skill implements CooldownSkill, ChargedSkill {

    private final RunningSkills running;
    private final DisplayObject<Component> actionBarComponent;

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseSlowDuration;
    private double slowDurationIncreasePerLevel;
    @Getter
    private int slowStrength;

    @Inject
    WolfsPounce(Champions champions, ChampionsManager championsManager, RunningSkills running) {
        super(champions, championsManager);
        this.running = running;
        this.actionBarComponent = ChargeData.getActionBar(this, running);
    }

    @Override
    public String getName() {
        return "Wolfs Pounce";
    }

    @Override
    public Component[] getDescription(int level) {
        Component chargePerSecond = getValueComponent(SkillStat.CHARGE_RATE, this::getChargePerSecond, level, 0);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component slowDuration = getValueComponent(this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slownessII = Translations.component("champions.skill.effect.slowness",
                Component.text("II")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.wolfs-pounce.description", chargePerSecond, damage, slowDuration, cooldown, slownessII);
    }

    public double getChargePerSecond(int level) {
        return baseCharge + chargeIncreasePerLevel * (level - 1);
    }

    public double getSlowDuration(int level) {
        return baseSlowDuration + ((level -1) * slowDurationIncreasePerLevel);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1d) * cooldownDecreasePerLevel;
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        return running.charge(Objects.requireNonNull(gamer.getPlayer()), this) == null && isHolding(gamer.getPlayer());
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
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 3.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.5, Double.class);
        baseSlowDuration = getConfig("baseSlowDuration", 3.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.0, Double.class);

        slowStrength = getConfig("slowStrength", 2, Integer.class);
    }

}
