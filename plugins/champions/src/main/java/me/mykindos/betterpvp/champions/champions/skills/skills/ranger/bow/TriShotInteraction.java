package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilInventory;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Tri-Shot, on left click with a bow: readies a volley of tridents. Each later left click, or melee swing with the
 * bow, throws one (each costs an arrow), at most one per {@code tridentDelay}; once the last is thrown the cooldown
 * starts. A trident's hit deals the skill's damage.
 * <p>
 * It is on the shared projectile path: the volley's size is the skill's projectile count, from a base of its
 * trident count, so Multishot adds two tridents to it, and each trident carries the use's modifiers (Multishot's
 * damage, Pierce, Chain). The tridents are thrown one at a time, so each keeps its own hits rather than sharing
 * Multishot's: a target can be hit by every trident of the volley, as before. Damage goes through the stat lookup.
 * <p>
 * The volley is kept in the actor scope and dropped on quit or death, as the listener's map was. A click while the
 * volley is readied throws a trident and costs nothing ({@link #beforeCosts}), as {@code canUse} did; the melee swing
 * and the trident's hit are background interactions on damage dealt at {@code NORMAL}, and its landing on a block on
 * the projectile-hit input. The tridents are {@link SkillProjectile}s, which draw their trail.
 */
@Singleton
public class TriShotInteraction extends ProjectileSkillInteraction<TriShot, Trident> {

    private static final double SPEED = 4;

    private final ActorStateStore state;
    private final SkillProjectiles projectiles;
    private final DamageEventProcessor damage;
    private final List<SkillInteraction<TriShot>> background;

    @Inject
    TriShotInteraction(TriShot skill, SkillLevelService levels, SkillCosts costs, ActorStateStore state,
                       SkillProjectiles projectiles, DamageEventProcessor damage) {
        super(skill, InteractionInputs.LEFT_CLICK, levels, costs);
        this.state = state;
        this.projectiles = projectiles;
        this.damage = damage;
        this.background = List.of(
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs, (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        damageDealt(player, level, event);
                    }
                }),
                new RangerHandler<>(skill, InteractionInputs.PROJECTILE_HIT, levels, costs, (player, level, context) -> {
                    final ProjectileHitEvent event = context.getOrNull(InputMeta.PROJECTILE_HIT_EVENT);
                    if (event != null && event.getHitEntity() == null && event.getEntity() instanceof Trident trident
                            && find(player, trident) != null) {
                        trident.remove();
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<TriShot>> getBackground() {
        return background;
    }

    @Override
    protected int baseCount(int level) {
        return skill.getNumTridents(level);
    }

    /**
     * A click while the volley is readied throws a trident, and is not a use.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        if (state.get(player.getUniqueId(), TriShot.VOLLEY).isPresent()) {
            shoot(player, level, System.currentTimeMillis());
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        return null;
    }

    /**
     * Readies the volley; nothing is thrown yet.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        final ProjectileModifiers modifiers = change.apply(modifiers(player, level));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2.5F, 2.0F);
        state.set(player.getUniqueId(), TriShot.VOLLEY, new TriShot.Volley(modifiers.count(), modifiers));
        skill.showVolley(player);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Throws the volley's next trident, unless the last went too recently or the player has no arrow. Once the volley
     * is thrown, its cooldown starts.
     */
    void shoot(@NotNull Player player, int level, long now) {
        final TriShot.Volley volley = state.get(player.getUniqueId(), TriShot.VOLLEY).orElse(null);
        if (volley == null || now - volley.getLastShot() < skill.getTridentDelay() * 1000L) {
            return;
        }
        if (!UtilInventory.contains(player, Material.ARROW, 1)) {
            UtilMessage.message(player, skill.getName(), "champions.skill.ranger.tri-shot.need-arrow",
                    Translations.component("champions.skill.ranger.tri-shot.one-arrow").color(NamedTextColor.YELLOW));
            return;
        }
        if (player.getGameMode() != GameMode.CREATIVE) {
            UtilInventory.remove(player, Material.ARROW, 1);
        }

        volley.shoot(now);
        launch(player, level, player.getLocation().getDirection(), volley.getModifiers());
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 2.0F, 2.0F);

        if (volley.getShot() >= volley.getTotal()) {
            state.remove(player.getUniqueId(), TriShot.VOLLEY);
            costs.startCooldown(player, skill, level);
            skill.hideVolley(player);
        }
    }

    @Override
    public @Nullable Trident launch(@NotNull Player player, int level, @NotNull Vector direction,
                                    @NotNull ProjectileModifiers modifiers) {
        final Trident trident = player.launchProjectile(Trident.class);
        trident.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        trident.setVelocity(direction.clone().normalize().multiply(SPEED));
        trident.setShooter(player);
        if (modifiers.pierces() > 0) {
            trident.setPierceLevel(Math.min(127, modifiers.pierces()));
        }
        projectiles.track(player, skill, new Thrown(trident, modifiers));
        return trident;
    }

    /**
     * Damage the player dealt: a melee swing with the bow throws a trident, and a trident's hit deals the skill's
     * damage.
     */
    void damageDealt(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (event.getProjectile() instanceof Trident trident) {
            final Thrown thrown = find(player, trident);
            if (thrown != null && event.isDamageeLiving()) {
                tridentHit(player, level, event, thrown);
            }
            return;
        }
        if (event.getCause().getCategories().contains(DamageCauseCategory.MELEE) && skill.isHolding(player)) {
            shoot(player, level, System.currentTimeMillis());
        }
    }

    private void tridentHit(@NotNull Player player, int level, @NotNull DamageEvent event, @NotNull Thrown thrown) {
        final LivingEntity target = event.getLivingDamagee();
        final ProjectileModifiers modifiers = thrown.modifiers;
        final int hit = thrown.hits.size();
        thrown.hits.add(target.getUniqueId());
        final double amount = modifiers.hitDamage(
                modifiers.damage(skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level))), hit);

        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.5f, 0.7f);
        player.getWorld().playSound(target.getLocation(), Sound.ENTITY_ARROW_HIT, 0.5f, 1.0f);
        if (thrown.trident.getPierceLevel() <= hit) {
            thrown.trident.remove();
        }
        event.setDamage(amount);
        event.addReason(skill.getName());
        event.setDamageDelay(0);

        if (modifiers.chains() > 0) {
            ProjectileChain.jump(player, target, amount, modifiers, thrown.hits,
                    (next, jump) -> damage.processDamageEvent(new DamageEvent(next, player, null,
                            new SkillDamageCause(skill).withBukkitCause(PROJECTILE), jump, skill.getName())));
        }
    }

    private @Nullable Thrown find(@NotNull Player player, @NotNull Trident trident) {
        for (SkillProjectile tracked : projectiles.<SkillProjectile>of(player, skill)) {
            if (tracked instanceof Thrown thrown && thrown.trident == trident) {
                return thrown;
            }
        }
        return null;
    }

    /**
     * A thrown trident: its trail while it flies, and the targets it has hit.
     */
    static final class Thrown implements SkillProjectile {

        private final Trident trident;
        private final ProjectileModifiers modifiers;
        private final Set<UUID> hits = new HashSet<>();

        Thrown(@NotNull Trident trident, @NotNull ProjectileModifiers modifiers) {
            this.trident = trident;
            this.modifiers = modifiers;
        }

        @Override
        public void tick() {
            if (!trident.isInBlock()) {
                final Location location = trident.getLocation();
                new ParticleBuilder(Particle.FALLING_WATER)
                        .location(location)
                        .count(4)
                        .offset(0.1, 0.1, 0.1)
                        .speed(0)
                        .receivers(60)
                        .spawn();
            }
        }

        @Override
        public boolean isFinished() {
            return trident.isDead() || !trident.isValid();
        }

        @Override
        public void finish() {
        }

        @Override
        public void discard() {
            trident.remove();
        }
    }
}
