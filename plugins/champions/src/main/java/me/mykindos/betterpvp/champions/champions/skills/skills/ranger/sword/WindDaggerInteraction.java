package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.data.DaggerProjectile;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Wind Dagger, on right click with a sword: throws the sword's likeness straight ahead, hurting the first enemy it
 * hits. Each melee hit takes time off its cooldown.
 * <p>
 * It is on the shared projectile path, so Multishot, Pierce and Chain work on it. A throw replaces the ranger's
 * daggers still in flight, as the listener's map did. The daggers are {@link DaggerProjectile}s kept by
 * {@code SkillProjectiles}; the cooldown reduction is a background interaction on damage dealt at {@code NORMAL}.
 * Damage goes through the stat lookup.
 */
@Singleton
public class WindDaggerInteraction extends ProjectileSkillInteraction<WindDagger, DaggerProjectile> {

    private final DamageEventProcessor damage;
    private final CooldownManager cooldowns;
    private final SkillProjectiles projectiles;
    private final List<SkillInteraction<WindDagger>> background;

    @Inject
    WindDaggerInteraction(WindDagger skill, SkillLevelService levels, SkillCosts costs, DamageEventProcessor damage,
                          CooldownManager cooldowns, SkillProjectiles projectiles) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.damage = damage;
        this.cooldowns = cooldowns;
        this.projectiles = projectiles;
        this.background = List.of(new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs,
                (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        reduceCooldown(player, level, event);
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<WindDagger>> getBackground() {
        return background;
    }

    /**
     * The ranger's daggers in flight are replaced by this throw's.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        projectiles.discard(player, skill);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.0F, 2.0F);
        return super.fire(player, level, context, aim, change);
    }

    @Override
    public @Nullable DaggerProjectile launch(@NotNull Player player, int level, @NotNull Vector direction,
                                             @NotNull ProjectileModifiers modifiers) {
        final Location origin = player.getEyeLocation().add(direction.clone().normalize());
        final DaggerProjectile dagger = new DaggerProjectile(
                player,
                skill.getHitboxSize(),
                origin,
                (long) (skill.getDuration() * 1000),
                player.getInventory().getItemInMainHand(),
                skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level)),
                skill,
                damage,
                modifiers);
        dagger.redirect(direction.clone().multiply(skill.getSpeed()));
        projectiles.track(player, skill, dagger);
        return dagger;
    }

    /** A melee hit takes time off the cooldown. */
    void reduceCooldown(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (event.isCancelled() || !event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return;
        }
        cooldowns.reduceCooldown(player, skill.getName(), skill.getCooldownReduction(level));
    }
}
