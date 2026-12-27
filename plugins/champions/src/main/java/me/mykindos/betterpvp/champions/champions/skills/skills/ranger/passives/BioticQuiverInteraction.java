package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerShot;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Biotic Quiver: the ranger's arrows heal an ally they hit, or the ranger themself if a weak upward shot comes back
 * down on them, and give an enemy they hit anti-heal. Either starts the cooldown, and none works while it runs.
 * <p>
 * Each arrow is marked on its launch and kept as a {@link RangerShot}, done once it lands. The enemy hit is on damage
 * dealt at {@code LOW}, where the listener ran. The ranger's last upward shot is kept in the actor scope; catching it
 * is a background interaction on the tick input, and its landing anywhere else one on the projectile hit. The healing
 * and the anti-heal's duration go through the stat lookup.
 * <p>
 * It stays a {@link Listener} for the ally hit: hitting an ally fires no damage event, and the arrow's hit has to be
 * cancelled before it lands, which the projectile hit input, run at {@code MONITOR}, is too late for.
 */
@Singleton
public class BioticQuiverInteraction extends SkillInteraction<BioticQuiver> implements Listener {

    /** The ranger's last arrow shot steeply upward, while it may still come back down on them. */
    static final ActorKey<Upward> UPWARD = ActorKey.of("biotic-quiver:upward");

    private final SkillProjectiles projectiles;
    private final ClientManager clients;
    private final CooldownManager cooldowns;
    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<BioticQuiver>> background;

    @Inject
    BioticQuiverInteraction(BioticQuiver skill, SkillLevelService levels, SkillCosts costs, SkillProjectiles projectiles,
                            ClientManager clients, CooldownManager cooldowns, EffectManager effects, ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_LOW, levels, costs);
        this.projectiles = projectiles;
        this.clients = clients;
        this.cooldowns = cooldowns;
        this.effects = effects;
        this.state = state;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.PROJECTILE_LAUNCH, levels, costs, (player, level, context) -> {
                    if (context.getOrNull(InputMeta.PROJECTILE) instanceof Arrow arrow) {
                        launch(player, arrow);
                    }
                }),
                new RangerHandler<>(skill, InteractionInputs.PROJECTILE_HIT, levels, costs, (player, level, context) -> {
                    final ProjectileHitEvent event = context.getOrNull(InputMeta.PROJECTILE_HIT_EVENT);
                    final Upward upward = state.get(player.getUniqueId(), UPWARD).orElse(null);
                    if (event != null && upward != null && upward.arrow == event.getEntity()) {
                        state.remove(player.getUniqueId(), UPWARD);
                    }
                }),
                new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs,
                        (player, level, context) -> catchUpward(player, level)));
    }

    @Override
    public @NotNull List<SkillInteraction<BioticQuiver>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            enemyHit(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** Marks the arrow, and remembers it if it was shot steeply upward. */
    void launch(@NotNull Player player, @NotNull Arrow arrow) {
        projectiles.track(player, skill, new RangerShot(arrow, null, 1));
        final Vector velocity = arrow.getVelocity();
        if (velocity.getY() / velocity.length() >= 0.5) {
            state.set(player.getUniqueId(), UPWARD, new Upward(arrow, velocity));
        }
    }

    /** A marked arrow hit an enemy: anti-heal. */
    void enemyHit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (!(event.getProjectile() instanceof Arrow arrow) || !event.isDamageeLiving()) {
            return;
        }
        final LivingEntity damagee = event.getLivingDamagee();
        if (UtilEntity.isEntityFriendly(player, damagee) || RangerShot.take(projectiles, player, skill, arrow) == null) {
            return;
        }
        state.remove(player.getUniqueId(), UPWARD);
        onHit(player, damagee, level);
        arrow.remove();
        event.addReason(skill.getName());
    }

    /** A marked arrow hit an ally: it heals them instead of landing. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFriendly(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow) || !(event.getHitEntity() instanceof LivingEntity damagee)
                || !(arrow.getShooter() instanceof Player damager)) {
            return;
        }
        final int level = levels.getEffectiveLevel(damager, skill);
        if (level <= 0 || !UtilEntity.isEntityFriendly(damager, damagee)
                || RangerShot.take(projectiles, damager, skill, arrow) == null) {
            return;
        }
        state.remove(damager.getUniqueId(), UPWARD);
        onHit(damager, damagee, level);
        arrow.remove();
        event.setCancelled(true);
    }

    /** A weak upward shot coming back down on the ranger heals them. */
    void catchUpward(@NotNull Player player, int level) {
        final Upward upward = state.get(player.getUniqueId(), UPWARD).orElse(null);
        if (upward == null || RangerShot.find(projectiles, player, skill, upward.arrow) == null) {
            return;
        }
        final Arrow arrow = upward.arrow;
        if (arrow.getVelocity().getY() >= 0 || upward.initialVelocity.length() >= 0.5) {
            return;
        }
        final RayTraceResult result = arrow.getWorld().rayTraceEntities(arrow.getLocation(), arrow.getLocation().getDirection(),
                0.5, 0.2, entity -> entity instanceof LivingEntity);
        if (result == null || !player.equals(result.getHitEntity())) {
            return;
        }
        state.remove(player.getUniqueId(), UPWARD);
        onHit(player, player, level);
        arrow.remove();
    }

    /** Heals an ally (or the ranger), or gives an enemy anti-heal, unless the cooldown runs. */
    void onHit(@NotNull Player damager, @NotNull LivingEntity target, int level) {
        if (cooldowns.hasCooldown(damager, skill.getName())) {
            return;
        }
        cooldowns.use(damager, skill.getName(), skill.getCooldown(damager, level), false, true, skill.isCancellable());

        final Component name = skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
        if (UtilEntity.isEntityFriendly(damager, target)) {
            // Both are the shooter's, as they always were, so every heal is counted as a self-heal
            final StatContainer damagerContainer = clients.search().online(damager).getStatContainer();
            final StatContainer targetContainer = clients.search().online(damager).getStatContainer();
            final double actualHealth = UtilEntity.health(target,
                    skill.stat(damager, SkillStat.HEALING, skill.getFriendlyHealthRestoredOnHit(level)));
            if (damagerContainer.getUniqueId().equals(targetContainer.getUniqueId())) {
                damagerContainer.incrementStat(ClientStat.HEAL_SELF_BIOTIC_QUIVER, actualHealth);
            } else {
                damagerContainer.incrementStat(ClientStat.HEAL_DEALT_BIOTIC_QUIVER, actualHealth);
                targetContainer.incrementStat(ClientStat.HEAL_RECEIVED_BIOTIC_QUIVER, actualHealth);
            }
            target.getWorld().spawnParticle(Particle.HEART, target.getLocation().add(0, 1.5, 0), 5, 0.5, 0.5, 0.5, 0);
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 2, 1.5F);
            UtilMessage.message(damager, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                    Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), name);
            if (!damager.equals(target)) {
                UtilMessage.message(target, skill.getClassType().getDisplayName(), "champions.skill.hit-by-alt",
                        Component.text(damager.getName(), NamedTextColor.YELLOW), name);
            }
            return;
        }
        effects.addEffect(target, damager, EffectTypes.ANTI_HEAL, 1,
                (long) (skill.stat(damager, SkillStat.DURATION, skill.getNaturalRegenerationDisabledDuration(level)) * 1000));
        UtilMessage.message(damager, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), name);
        UtilMessage.message(target, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                Component.text(damager.getName(), NamedTextColor.YELLOW), name);
    }

    /** An arrow shot steeply upward, and how fast it was shot. */
    record Upward(@NotNull Arrow arrow, @NotNull Vector initialVelocity) {
    }
}
