package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerShot;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.ChampionsCombatConfig;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Farshot: an arrow the ranger shoots deals damage by how far it flew, from the minimum up to the maximum at the
 * skill's distance.
 * <p>
 * The shot is marked on the bow shot, which reaches every chain, and kept as a {@link RangerShot} with its trail; its
 * damage is set on damage dealt at {@code LOW}, the earliest a skill can act (the listener ran at {@code LOWEST}). The
 * maximum goes through the stat lookup.
 */
@Singleton
public class FarshotInteraction extends SkillInteraction<Farshot> {

    private final SkillProjectiles projectiles;
    private final TypedConfig<ChampionsCombatConfig> combatConfig;
    private final List<SkillInteraction<Farshot>> background;

    @Inject
    FarshotInteraction(Farshot skill, SkillLevelService levels, SkillCosts costs, SkillProjectiles projectiles,
                       TypedConfig<ChampionsCombatConfig> combatConfig) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_LOW, levels, costs);
        this.projectiles = projectiles;
        this.combatConfig = combatConfig;
        this.background = List.of(new RangerHandler<>(skill, InteractionInputs.BOW_SHOOT, levels, costs,
                (player, level, context) -> {
                    final EntityShootBowEvent event = context.getOrNull(InputMeta.BOW_SHOOT_EVENT);
                    if (event != null) {
                        shoot(player, event.getProjectile());
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<Farshot>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            hit(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** Marks the arrow, unless something stops the skill being used. */
    void shoot(@NotNull Player player, @NotNull Entity projectile) {
        if (!(projectile instanceof Arrow arrow)
                || UtilServer.callEvent(new PlayerCanUseSkillEvent(player, skill)).isCancelled()) {
            return;
        }
        projectiles.track(player, skill, new RangerShot(arrow,
                location -> Particle.FIREWORK.builder().location(location).receivers(60).speed(0).spawn(), 4));
    }

    /** A marked arrow's hit deals damage by how far it flew. */
    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        final RangerShot shot = RangerShot.take(projectiles, player, skill, event.getProjectile());
        if (shot == null) {
            return;
        }
        final double distance = UtilMath.offset(shot.getOrigin(), event.getDamagee().getLocation());
        final double maxDamage = skill.stat(player, SkillStat.DAMAGE, skill.getMaxDamage(level));
        final double distanceFactor = Math.min(distance / skill.getMaxDistance(level), 1.0);
        final double damageMultiplier = Math.pow(distanceFactor, 2);
        final double scaledDamage = skill.getMinDamage(level) + (damageMultiplier * maxDamage);

        if (scaledDamage > combatConfig.get().getArrowBaseDamage()) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.farshot.damage",
                    skill.getDisplayName().color(NamedTextColor.GREEN),
                    Component.text(String.format("%.1f", scaledDamage), NamedTextColor.YELLOW));
        }
        event.getDamagee().getWorld().playSound(event.getDamagee().getLocation(), Sound.ENTITY_BREEZE_JUMP,
                (float) (2.0F * damageMultiplier), 1.5f);
        event.setDamage(scaledDamage);
        event.addReason(skill.getName() + (distance > skill.getDeathMessageThreshold() ? " (" + (int) distance + " blocks)" : ""));
    }
}
