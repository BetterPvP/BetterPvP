package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.data.SkullsplitterProjectile;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;

/**
 * Skullsplitter, on right click with an axe: throw a spinning axe that pulls the brute after it to wherever it lands,
 * and makes an enemy it hits bleed. A new throw takes back an axe still out.
 * <p>
 * The throw goes through the shared projectile path, one axe per direction of the volley, and
 * {@link SkillProjectiles} keeps the axes moving (and takes them away on quit, death or losing the skill) instead of
 * the skill's own map and updater. The bleed lasts the skill's duration and its damage is the skill's damage, both
 * through the stat lookup (the listener skill dealt as much damage as the bleed lasted seconds, which is the base
 * here).
 */
@Singleton
public class SkullsplitterInteraction extends ProjectileSkillInteraction<Skullsplitter, SkullsplitterProjectile> {

    /** How far above the look direction the axe is thrown. */
    private static final double LOFT_DEGREES = 8;

    private final EffectManager effects;
    private final DamageEventProcessor damageEventProcessor;
    private final SkillProjectiles projectiles;

    @Inject
    SkullsplitterInteraction(Skullsplitter skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                             DamageEventProcessor damageEventProcessor, SkillProjectiles projectiles) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.effects = effects;
        this.damageEventProcessor = damageEventProcessor;
        this.projectiles = projectiles;
    }

    /**
     * A new throw takes back any axe still out first, as the listener skill did.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        projectiles.discard(player, skill);
        return super.fire(player, level, context, aim, change);
    }

    /**
     * The axe is thrown a little above where the brute looks.
     */
    @Override
    public @NotNull Vector aim(@NotNull Player player) {
        return player.getLocation().getDirection().normalize()
                .add(new Vector(0, Math.sin(Math.toRadians(LOFT_DEGREES)), 0)).normalize();
    }

    @Override
    public @Nullable SkullsplitterProjectile launch(@NotNull Player player, int level, @NotNull Vector direction,
                                                    @NotNull ProjectileModifiers modifiers) {
        final Vector side = player.getLocation().getDirection().crossProduct(new Vector(0, 1, 0)).normalize();
        final Location rightHand = player.getLocation().add(0, 1, 0).add(side.multiply(0.3));

        final SkullsplitterProjectile projectile = new SkullsplitterProjectile(
                player,
                skill.getHitboxSize(),
                rightHand,
                (long) (skill.getDuration() * 1000),
                new ItemStack(Material.MACE),
                skill.stat(player, SkillStat.DURATION, skill.getBleedSeconds(level)),
                modifiers.damage(skill.stat(player, SkillStat.DAMAGE, skill.getBleedSeconds(level))),
                skill.getPullStrength(),
                skill,
                effects,
                damageEventProcessor,
                modifiers);
        projectile.redirect(direction.clone().multiply(skill.getProjectileSpeed()));
        projectiles.track(player, skill, projectile);
        return projectile;
    }

    /**
     * One sound per throw, and the axes of a throw share one pull, so the brute is pulled to whichever lands first.
     */
    @Override
    protected @NotNull InteractionResult fired(@NotNull Player player, int level, @NotNull InteractionContext context,
                                               @NotNull List<SkullsplitterProjectile> launched) {
        final AtomicBoolean pulled = new AtomicBoolean();
        launched.forEach(axe -> axe.setPulled(pulled));
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.6F, 1.6F);
        return InteractionResult.Success.ADVANCE;
    }
}
