package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data.BloodSphereProjectile;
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
import java.util.function.Predicate;

/**
 * Crimson Tide (CLANS-220), the skill-specific override of Blood Sphere: while the warlock keeps holding the right
 * click that sent the orb, it follows their crosshair, turning toward the point they look at just past it, without losing
 * speed. Once they let go it flies on its own as Blood Sphere's does. The next right click while it is out
 * brings it back at once: the health it drained is given straight away instead of after its flight home.
 * <p>
 * The orb, its drain, the projectile modifiers and the costs are Blood Sphere's (the launch is
 * {@link BloodSphereInteraction#launch}). Whether the warlock is still holding the launch click is kept in their
 * actor scope under {@link #STEERING}; the steering runs on the tick input, whatever they hold.
 * <p>
 * Only the player with the crystal in their held sword gets this; everyone else's Blood Sphere is Blood Sphere.
 */
public class CrimsonTideInteraction extends ProjectileSkillInteraction<BloodSphere, BloodSphereProjectile> {

    /** Set from the launch until the warlock first lets go of right click. */
    static final ActorKey<Boolean> STEERING = ActorKey.of("crimson_tide:steering");

    /** How far past the orb, along the crosshair, it is steered toward, in blocks. */
    static final double LEAD = 2.0;

    private final BloodSphereInteraction sphere;
    private final ActorStateStore state;
    private final Predicate<Player> holdingRightClick;
    private final List<SkillInteraction<BloodSphere>> background;

    public CrimsonTideInteraction(@NotNull BloodSphereInteraction sphere, @NotNull SkillLevelService levels,
                                  @NotNull SkillCosts costs, @NotNull ActorStateStore state,
                                  @NotNull Predicate<Player> holdingRightClick) {
        super(sphere.getSkill(), InteractionInputs.RIGHT_CLICK, levels, costs);
        this.sphere = sphere;
        this.state = state;
        this.holdingRightClick = holdingRightClick;
        this.background = List.of(new Steer());
    }

    @Override
    public @NotNull List<SkillInteraction<BloodSphere>> getBackground() {
        return background;
    }

    /**
     * With an orb out, a click is either the held launch click (ignored while steering) or a recall, which brings
     * every orb back at once. Neither costs anything.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        final List<BloodSphereProjectile> spheres = sphere.spheres(player);
        if (spheres.isEmpty()) {
            return null;
        }
        if (steering(player)) {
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
        return sphere.fired(player, level, context, launched);
    }

    /**
     * @return whether the warlock is still holding the click that sent their orb
     */
    boolean steering(@NotNull Player player) {
        return state.get(player.getUniqueId(), STEERING).isPresent();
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
     * One tick of steering: while the launch click is held, each orb still out turns toward where the warlock looks;
     * once it is let go, steering ends for good.
     */
    void steer(@NotNull Player player) {
        if (!steering(player)) {
            return;
        }
        final List<BloodSphereProjectile> spheres = sphere.spheres(player);
        if (spheres.isEmpty() || !holdingRightClick.test(player)) {
            state.remove(player.getUniqueId(), STEERING);
            return;
        }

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
            orb.steer(aimed.subtract(at.toVector()));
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
