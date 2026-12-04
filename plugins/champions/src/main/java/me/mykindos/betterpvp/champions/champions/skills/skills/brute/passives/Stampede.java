package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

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
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Stampede: its config and description. What it does is {@link StampedeInteraction}; unequipping the skill ends a
 * stampede in progress.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DAMAGE, SkillTag.MOVEMENT})
public class Stampede extends Skill implements PassiveSkill {

    private final ActorStateStore state;
    private double durationPerStack;
    private double damage;
    @Getter
    private int maxSpeedStrength;
    private double durationPerStackDecreasePerLevel;
    private double damageIncreasePerLevel;
    private double knockback;
    private double knockbackIncreasePerLevel;

    @Inject
    Stampede(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    @Override
    public String getName() {
        return "Stampede";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDurationPerStack, level);
        Component speed = Translations.component("champions.skill.effect.speed",
                Component.text(UtilFormat.getRomanNumeral(maxSpeedStrength))).color(NamedTextColor.WHITE);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component knockback = getValueComponent(this::getBonusKnockback, level, 100, 0, "%");
        Component speedLabel = Translations.component("champions.skill.effect.speed.name").color(NamedTextColor.WHITE);
        return Translations.componentLines(
                "champions.skill.brute.stampede.description",
                duration,
                speed,
                damage,
                knockback,
                speedLabel
        );
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        state.remove(player.getUniqueId(), StampedeInteraction.STAMPEDE);
        championsManager.getEffects().removeEffect(player, EffectTypes.SPEED, getName());
    }

    public double getDamage(int level) {
        return damage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getBonusKnockback(int level) {
        return knockback + ((level - 1) * knockbackIncreasePerLevel);
    }

    public double getDurationPerStack(int level) {
        return durationPerStack - ((level - 1) * durationPerStackDecreasePerLevel);
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        durationPerStack = getConfig("durationPerStack", 4.0, Double.class);
        durationPerStackDecreasePerLevel = getConfig("durationPerStackDecreasePerLevel", 1.0, Double.class);
        damage = getConfig("damage", 0.5, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        maxSpeedStrength = getConfig("maxSpeedStrength", 3, Integer.class);
        knockbackIncreasePerLevel = getConfig("knockbackIncreasePerLevel", 0.0, Double.class);
        knockback = getConfig("knockback", 0.25, Double.class);
    }
}
