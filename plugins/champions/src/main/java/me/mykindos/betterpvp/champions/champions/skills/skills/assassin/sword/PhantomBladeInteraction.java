package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.data.PhantomBladeProjectile;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.location.Teleports;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;

/**
 * Phantom Blade, on right click with a sword: throw the held blade through every enemy in its path, then right click
 * again while it hangs where it stopped to recall to it. A melee hit on a player soon after a recall takes time off
 * the cooldown.
 * <p>
 * The throw goes through the shared projectile path, one blade per direction of the volley, and
 * {@link SkillProjectiles} keeps the blades moving instead of the skill's own map and tick loop. The listener skill
 * hid the recall in {@code canUse}, which ran after every gate but before the cooldown and refused the use; here it is
 * {@link #beforeCosts}, the same step. The cooldown reduction was a damage listener at {@code NORMAL} and is now a
 * background interaction there. When the player last recalled is kept in the actor scope for the hit window.
 */
@Singleton
public class PhantomBladeInteraction extends ProjectileSkillInteraction<PhantomBlade, PhantomBladeProjectile> {

    /** Set when the player recalls, for as long as a melee hit can still reduce the cooldown. */
    static final ActorKey<Boolean> RECALLED = ActorKey.of("phantom_blade:recalled");

    private final TeleportRules teleportRules;
    private final DamageEventProcessor damageEventProcessor;
    private final CooldownManager cooldowns;
    private final ActorStateStore state;
    private final SkillProjectiles projectiles;
    private final List<SkillInteraction<PhantomBlade>> background;

    @Inject
    PhantomBladeInteraction(PhantomBlade skill, SkillLevelService levels, SkillCosts costs,
                            TeleportRules teleportRules, DamageEventProcessor damageEventProcessor,
                            CooldownManager cooldowns, ActorStateStore state, SkillProjectiles projectiles) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.teleportRules = teleportRules;
        this.damageEventProcessor = damageEventProcessor;
        this.cooldowns = cooldowns;
        this.state = state;
        this.projectiles = projectiles;
        this.background = List.of(new RecallHit());
    }

    @Override
    public @NotNull List<SkillInteraction<PhantomBlade>> getBackground() {
        return background;
    }

    /**
     * With a blade out, the click recalls to it instead of throwing, which costs nothing.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        final List<PhantomBladeProjectile> blades = projectiles.of(player, skill);
        if (blades.isEmpty()) {
            return null;
        }
        recall(player, level, blades.getFirst());
        return InteractionResult.Success.ADVANCE;
    }

    @Override
    public @Nullable PhantomBladeProjectile launch(@NotNull Player player, int level, @NotNull Vector direction,
                                                   @NotNull ProjectileModifiers modifiers) {
        final ItemStack blade = player.getInventory().getItemInMainHand();
        final Location origin = player.getEyeLocation().add(direction);

        final PhantomBladeProjectile projectile = new PhantomBladeProjectile(
                player,
                skill.getHitboxSize(),
                origin,
                (long) (skill.getFlightDuration() * 1000),
                (long) (skill.getAnchorDuration(level) * 1000),
                blade,
                modifiers.damage(skill.getDamage(level)),
                skill,
                damageEventProcessor,
                modifiers);
        projectile.redirect(direction.clone().multiply(skill.getSpeed()));
        projectiles.track(player, skill, projectile);
        return projectile;
    }

    /**
     * The blade already passes through every enemy in its path.
     */
    @Override
    public boolean piercesEveryTarget() {
        return true;
    }

    @Override
    protected @NotNull InteractionResult fired(@NotNull Player player, int level, @NotNull InteractionContext context,
                                               @NotNull List<PhantomBladeProjectile> launched) {
        final Location origin = player.getEyeLocation().add(player.getLocation().getDirection());
        new SoundEffect(Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.6f, 0.8f).play(origin);
        new SoundEffect(Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.5f, 0.6f).play(origin);
        return InteractionResult.Success.ADVANCE;
    }

    private void recall(Player player, int level, PhantomBladeProjectile blade) {
        final Location from = player.getLocation().clone();
        final Location target = blade.getAnchorLocation();
        final Vector direction = target.toVector().subtract(from.toVector());

        Teleports.teleportToward(teleportRules, player, direction, direction.length(), false, success -> {
            if (!Boolean.TRUE.equals(success)) {
                UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.failed",
                        skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
                return;
            }

            projectiles.discard(player, skill);
            state.set(player.getUniqueId(), RECALLED, true,
                    Duration.ofMillis((long) (skill.getHitWindow(level) * 1000)));

            drawRecallTrail(from.add(0, player.getHeight() / 2, 0), player.getLocation().add(0, player.getHeight() / 2, 0));
            new SoundEffect(Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.8f, 0.8f).play(from);
            new SoundEffect(Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.2f, 0.8f).play(player.getLocation());
        });
    }

    private void drawRecallTrail(Location from, Location to) {
        final Vector step = to.toVector().subtract(from.toVector());
        final double distance = step.length();
        if (distance <= 0) {
            return;
        }

        step.normalize().multiply(0.4);
        final Location point = from.clone();
        for (double travelled = 0; travelled < distance; travelled += 0.4) {
            final Color color = Math.random() > 0.5 ? Color.fromRGB(184, 56, 207) : Color.fromRGB(174, 52, 179);
            Particle.DUST.builder()
                    .location(point)
                    .count(1)
                    .speed(0.5)
                    .data(new Particle.DustOptions(color, 1.3f))
                    .receivers(60)
                    .spawn();
            point.add(step);
        }
    }

    /** A melee hit on a player within the hit window after a recall takes time off the cooldown, once. */
    private final class RecallHit extends SkillInteraction<PhantomBlade> {

        private RecallHit() {
            super(PhantomBladeInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL,
                    PhantomBladeInteraction.this.levels, PhantomBladeInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event == null || !event.getCause().getCategories().contains(DamageCauseCategory.MELEE)
                    || !(event.getDamagee() instanceof Player)) {
                return InteractionResult.Success.ADVANCE;
            }
            if (state.remove(player.getUniqueId(), RECALLED).isPresent()) {
                cooldowns.reduceCooldown(player, skill.getName(), skill.getCooldownReduction(level));
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
