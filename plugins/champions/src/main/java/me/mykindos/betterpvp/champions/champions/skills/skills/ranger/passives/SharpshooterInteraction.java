package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.data.StackingHitData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Sharpshooter: each arrow or trident in a row that hits something adds to the bonus damage of the next, up to a cap.
 * A miss, taking a hit, or too long between hits ends the streak.
 * <p>
 * The streak is kept in the actor scope (kept through death, as the listener's map was). The bonus is on damage dealt
 * at {@code NORMAL}, where the listener ran. A hit or a miss is a background interaction on the projectile hit, which
 * comes before the damage, as the listener's did; taking a hit is one on damage taken; the streak's end one on the
 * tick input, every 500 ms as the listener's updater was. Shots get their trail as {@link RangerShot}s, from the bow
 * shot and a thrown trident's launch. The bonus goes through the stat lookup.
 */
@Singleton
public class SharpshooterInteraction extends SkillInteraction<Sharpshooter> {

    /** The ranger's streak of hits. */
    static final ActorKey<StackingHitData> STREAK = ActorKey.keptOnDeath("sharpshooter:streak");

    private final SkillProjectiles projectiles;
    private final ActorStateStore state;
    private final List<SkillInteraction<Sharpshooter>> background;

    @Inject
    SharpshooterInteraction(Sharpshooter skill, SkillLevelService levels, SkillCosts costs, SkillProjectiles projectiles,
                            ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.projectiles = projectiles;
        this.state = state;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.BOW_SHOOT, levels, costs, (player, level, context) -> {
                    final EntityShootBowEvent event = context.getOrNull(InputMeta.BOW_SHOOT_EVENT);
                    if (event != null && event.getProjectile() instanceof Projectile projectile
                            && !UtilServer.callEvent(new PlayerCanUseSkillEvent(player, skill)).isCancelled()) {
                        trail(player, projectile);
                    }
                }),
                new RangerHandler<>(skill, InteractionInputs.PROJECTILE_LAUNCH, levels, costs, (player, level, context) -> {
                    if (context.getOrNull(InputMeta.PROJECTILE) instanceof Trident trident) {
                        trail(player, trident);
                    }
                }),
                new RangerHandler<>(skill, InteractionInputs.PROJECTILE_HIT, levels, costs, (player, level, context) -> {
                    final ProjectileHitEvent event = context.getOrNull(InputMeta.PROJECTILE_HIT_EVENT);
                    if (event != null) {
                        landed(player, event.getEntity(), event.getHitEntity());
                    }
                }),
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_TAKEN_NORMAL, levels, costs, (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null && event.getDamager() != null) {
                        struck(player);
                    }
                }),
                new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs, (player, level, context) -> {
                    if (Bukkit.getCurrentTick() % 10 == 0) {
                        expire(player, level, System.currentTimeMillis());
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<Sharpshooter>> getBackground() {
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

    private void trail(@NotNull Player player, @NotNull Projectile projectile) {
        projectiles.track(player, skill, new RangerShot(projectile,
                location -> Particle.WAX_ON.builder().location(location).receivers(60).speed(0).spawn(), 2));
    }

    /** An arrow or trident that hit something adds to the streak; one that missed ends it. */
    void landed(@NotNull Player player, @NotNull Projectile projectile, @Nullable Entity hitEntity) {
        if (!isValid(projectile)) {
            return;
        }
        RangerShot.take(projectiles, player, skill, projectile);
        if (hitEntity == null) {
            state.remove(player.getUniqueId(), STREAK);
            return;
        }
        final StackingHitData streak = state.get(player.getUniqueId(), STREAK).orElseGet(StackingHitData::new);
        streak.addCharge();
        state.set(player.getUniqueId(), STREAK, streak);
    }

    /** Being hit by something ends the streak. */
    void struck(@NotNull Player player) {
        state.remove(player.getUniqueId(), STREAK);
    }

    /** The streak's bonus on an arrow or trident's damage. */
    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (!(event.getProjectile() instanceof Projectile projectile) || !isValid(projectile)) {
            return;
        }
        final StackingHitData streak = state.get(player.getUniqueId(), STREAK).orElse(null);
        if (streak == null) {
            return;
        }
        final double damage = skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level));
        final double bonus = Math.min(streak.getCharge(), skill.getMaxConsecutiveHits(level) + 1) * damage - damage;
        event.addModifier(new SkillDamageModifier.Flat(skill, bonus));
        if (bonus > 0) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.sharpshooter.hits",
                    Component.text(String.valueOf(streak.getCharge()), NamedTextColor.YELLOW),
                    Component.text(String.format("%.2f", bonus), NamedTextColor.GREEN));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, (0.8f + (float) (streak.getCharge() * 0.2)));
        }
    }

    /** The streak ends once too long has passed since its last hit. */
    void expire(@NotNull Player player, int level, long now) {
        final StackingHitData streak = state.get(player.getUniqueId(), STREAK).orElse(null);
        if (streak == null || now <= streak.getLastHit() + (long) (skill.getDuration(level) * 1000L)) {
            return;
        }
        state.remove(player.getUniqueId(), STREAK);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.75f);
        final double damage = skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level));
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.sharpshooter.ended",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN),
                Component.text(String.valueOf(Math.min(skill.getMaxConsecutiveHits(level), streak.getCharge()) * damage),
                        NamedTextColor.YELLOW));
    }

    private static boolean isValid(@NotNull Projectile projectile) {
        return projectile instanceof Arrow || projectile instanceof Trident;
    }
}
