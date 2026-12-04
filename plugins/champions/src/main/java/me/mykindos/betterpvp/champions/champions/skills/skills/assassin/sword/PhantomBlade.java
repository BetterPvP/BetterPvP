package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Phantom Blade: its config and description. What it does is {@link PhantomBladeInteraction}, which throws the blade
 * through the shared projectile path; {@link SkillProjectiles} keeps the blade moving.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DAMAGE, SkillTag.MOVEMENT, SkillTag.OFFENSIVE})
public class PhantomBlade extends Skill implements CooldownSkill {

    private final SkillProjectiles projectiles;
    private final ActorStateStore state;

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double speed;
    private double flightDuration;
    private double hitboxSize;
    private double anchorDuration;
    private double hitWindow;
    private double baseCooldownReduction;
    private double cooldownReductionPerLevel;

    @Inject
    PhantomBlade(Champions champions, ChampionsManager championsManager, SkillProjectiles projectiles,
                 ActorStateStore state) {
        super(champions, championsManager);
        this.projectiles = projectiles;
        this.state = state;
    }

    @Override
    public String getName() {
        return "Phantom Blade";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component anchor = getValueComponent(this::getAnchorDuration, level);
        Component window = getValueComponent(this::getHitWindow, level);
        Component reduction = getValueComponent(this::getCooldownReduction, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.assassin.phantom-blade.description",
                damage,
                anchor,
                window,
                reduction,
                cooldown
        );
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getAnchorDuration(int level) {
        return anchorDuration;
    }

    public double getHitWindow(int level) {
        return hitWindow;
    }

    public double getCooldownReduction(int level) {
        return baseCooldownReduction + ((level - 1) * cooldownReductionPerLevel);
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    double getSpeed() {
        return speed;
    }

    double getFlightDuration() {
        return flightDuration;
    }

    double getHitboxSize() {
        return hitboxSize;
    }

    /**
     * Unequipping the skill takes the player's blade out of the world at once, and forgets a recall they could still
     * have hit out of.
     */
    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        projectiles.discard(player, this);
        state.remove(player.getUniqueId(), PhantomBladeInteraction.RECALLED);
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 4.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        speed = getConfig("speed", 20.0, Double.class);
        flightDuration = getConfig("flightDuration", 0.7, Double.class);
        hitboxSize = getConfig("hitboxSize", 0.6, Double.class);
        anchorDuration = getConfig("anchorDuration", 5.0, Double.class);
        hitWindow = getConfig("hitWindow", 3.0, Double.class);
        baseCooldownReduction = getConfig("baseCooldownReduction", 3.0, Double.class);
        cooldownReductionPerLevel = getConfig("cooldownReductionPerLevel", 1.0, Double.class);
    }
}
