package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data.BloodSphereProjectile;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Crimson Tide (CLANS-220), the skill-specific override of Blood Sphere: while the warlock keeps holding the right
 * click that sent the orb, it follows their crosshair, turning smoothly toward the point they look at just past it and
 * travelling at its slower steered speed, so it is easy to aim (both are Blood Sphere config values,
 * {@code crimsonTideSteerSpeed} and {@code crimsonTideTurnRate}). Once they let go it flies on its own as Blood Sphere's
 * does. The next right click while it is out
 * brings it back at once: the health it drained is given straight away instead of after its flight home.
 * <p>
 * The orb, its drain, the projectile modifiers and the costs are Blood Sphere's (the launch is
 * {@link BloodSphereInteraction#launch}). Whether the warlock is still holding the launch click is kept in their
 * actor scope under {@link #STEERING}; the steering runs on the tick input, whatever they hold.
 * <p>
 * Holding right click with a sword sends a fresh right click every few ticks, and the hold detector can miss a tick.
 * So a click counts as still held while the detector says so <em>or</em> the last click came less than
 * {@link #HOLD_GAP_MS} ago, and a click that follows another within that gap is the same hold, never a recall: only a
 * fresh press after letting go brings the orb back.
 * <p>
 * Only the player with the crystal in their held sword gets this; everyone else's Blood Sphere is Blood Sphere.
 */
public class CrimsonTideInteraction extends ProjectileSkillInteraction<BloodSphere, BloodSphereProjectile> {

    /** Set from the launch until the warlock first lets go of right click. */
    static final ActorKey<Boolean> STEERING = ActorKey.of("crimson_tide:steering");

    /** When the warlock's last right click with an orb out (or the launch) came, in milliseconds. */
    static final ActorKey<Long> LAST_CLICK = ActorKey.of("crimson_tide:last_click");

    /**
     * Clicks closer together than this are one held click, in milliseconds. A held right click repeats every 4 ticks
     * (200 ms), so this covers it with room to spare.
     */
    static final long HOLD_GAP_MS = 300;

    /** How far past the orb, along the crosshair, it is steered toward, in blocks. */
    static final double LEAD = 2.0;

    private final BloodSphereInteraction sphere;
    private final ActorStateStore state;
    private final Predicate<Player> holdingRightClick;
    private final List<SkillInteraction<BloodSphere>> background;
    private final LongSupplier clock;
    @AssistedInject
    public CrimsonTideInteraction(@Assisted @NotNull BloodSphereInteraction sphere, @NotNull SkillLevelService levels,
                                  @NotNull SkillCosts costs, @NotNull ActorStateStore state,
                                  @NotNull ClientManager clients) {
        this(sphere, levels, costs, state,
                player -> clients.search().online(player).getGamer().isHoldingRightClick(), System::currentTimeMillis);
    }

    /** Builds it from what it rewrites. */
    @AssistedFactory
    public interface Factory {
        @NotNull CrimsonTideInteraction create(@NotNull BloodSphereInteraction sphere);
    }

    CrimsonTideInteraction(@NotNull BloodSphereInteraction sphere, @NotNull SkillLevelService levels,
                           @NotNull SkillCosts costs, @NotNull ActorStateStore state,
                           @NotNull Predicate<Player> holdingRightClick, @NotNull LongSupplier clock) {
        super(sphere.getSkill(), InteractionInputs.RIGHT_CLICK, levels, costs);
        this.sphere = sphere;
        this.state = state;
        this.holdingRightClick = holdingRightClick;
        this.clock = clock;
        this.background = List.of(new Steer());
    }

    @Override
    public @NotNull List<SkillInteraction<BloodSphere>> getBackground() {
        return background;
    }

    /**
     * With an orb out, a click is either the held launch click repeating (ignored) or a fresh press, a recall, which
     * brings every orb back at once. Neither costs anything.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        final List<BloodSphereProjectile> spheres = sphere.spheres(player);
        if (spheres.isEmpty()) {
            return null;
        }
        final long now = clock.getAsLong();
        final boolean sameHold = state.get(player.getUniqueId(), LAST_CLICK)
                .map(last -> now - last <= HOLD_GAP_MS)
                .orElse(false);
        state.set(player.getUniqueId(), LAST_CLICK, now);
        if (steering(player) || sameHold) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        recall(player, spheres);
        return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }

    @Override
    public @Nullable BloodSphereProjectile launch(@NotNull Player player, int level, @NotNull Vector direction,
                                                  @NotNull ProjectileModifiers modifiers) {
        return sphere.launch(player, level, direction, modifiers);
    }

    @Override
    public boolean piercesEveryTarget() {
        return sphere.piercesEveryTarget();
    }

    @Override
    protected @NotNull InteractionResult fired(@NotNull Player player, int level, @NotNull InteractionContext context,
                                               @NotNull List<BloodSphereProjectile> launched) {
        state.set(player.getUniqueId(), STEERING, true);
        state.set(player.getUniqueId(), LAST_CLICK, clock.getAsLong());
        return sphere.fired(player, level, context, launched);
    }

    /**
     * @return whether the warlock is still holding the click that sent their orb
     */
    boolean steering(@NotNull Player player) {
        return state.get(player.getUniqueId(), STEERING).isPresent();
    }

    /**
     * @return whether the warlock is still holding right click: the detector says so, or their clicks still repeat
     */
    boolean held(@NotNull Player player) {
        if (holdingRightClick.test(player)) {
            return true;
        }
        final long now = clock.getAsLong();
        return state.get(player.getUniqueId(), LAST_CLICK).map(last -> now - last <= HOLD_GAP_MS).orElse(false);
    }

    /** Brings every orb back at once. */
    void recall(@NotNull Player player, @NotNull List<BloodSphereProjectile> spheres) {
        state.remove(player.getUniqueId(), STEERING);
        boolean returned = false;
        for (BloodSphereProjectile orb : spheres) {
            if (!orb.isMarkForRemoval()) {
                orb.returnNow();
                returned = true;
            }
        }
        if (returned) {
            UtilMessage.message(player, skill.getName(), "champions.skill.warlock.blood-sphere.recalled", skill.getDisplayName().color(NamedTextColor.GREEN));
        }
    }

    /**
     * One tick of steering: while the launch click is held, each orb still out turns toward where the warlock looks, at
     * its steered speed;
     * once it is let go, steering ends for good.
     */
    void steer(@NotNull Player player) {
        if (!steering(player)) {
            return;
        }
        final List<BloodSphereProjectile> spheres = sphere.spheres(player);
        if (spheres.isEmpty() || !held(player)) {
            state.remove(player.getUniqueId(), STEERING);
            return;
        }

        final double speed = skill.getCrimsonTideSteerSpeed();
        final double turnRate = Math.toRadians(skill.getCrimsonTideTurnRate());
        final Location eye = player.getEyeLocation();
        final Vector look = eye.getDirection();
        for (BloodSphereProjectile orb : spheres) {
            if (orb.isImpacted()) {
                continue;
            }
            final Location at = orb.getLocation();
            if (at.getWorld() != eye.getWorld()) {
                continue;
            }
            // Aim a little past the orb along the crosshair, so it keeps moving forward while it closes in on the line
            final double distance = at.distance(eye) + LEAD;
            final Vector aimed = eye.toVector().add(look.clone().multiply(distance));
            orb.steer(aimed.subtract(at.toVector()), speed, turnRate);
        }
    }

    /** Steers the orb on every tick, whatever the warlock holds. */
    private final class Steer extends SkillInteraction<BloodSphere> {

        private Steer() {
            super(CrimsonTideInteraction.this.skill, InteractionInputs.TICK, CrimsonTideInteraction.this.levels,
                    CrimsonTideInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            steer(player);
            return InteractionResult.Success.ADVANCE;
        }
    }
}
