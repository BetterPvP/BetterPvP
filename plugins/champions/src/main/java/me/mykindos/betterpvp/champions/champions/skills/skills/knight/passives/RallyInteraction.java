package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.location.Surfaces;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Collection;
import java.util.Optional;

/**
 * Rally, on dropping a weapon: plants a banner that gives resistance, and no knockback, to the knight and their allies
 * inside its ring for a few seconds.
 * <p>
 * It was a toggle skill, used through {@code PlayerUseToggleSkillEvent}. It now fires the same use event as every
 * active skill on interactions, so its gates, costs and "used" message are unchanged.
 * <p>
 * <b>Why this is still a listener.</b> The no-knockback part applies to every player standing in the ring, and those
 * allies don't have Rally, so no chain of theirs carries it. Who is buffed is kept in each buffed player's actor scope
 * with the short lifetime the listener's map gave it, which also drops it on death and quit as before.
 */
@Singleton
public class RallyInteraction extends SkillInteraction<Rally> implements Listener {

    /** Set on each player inside a rally ring, for a moment, refreshed every tick they stay in. */
    static final ActorKey<Boolean> BUFFED = ActorKey.of("rally:buffed");

    private final Champions champions;
    private final EffectManager effects;
    private final ActorStateStore state;

    @Inject
    RallyInteraction(Rally skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                     EffectManager effects, ActorStateStore state, ToggleDrops drops) {
        super(skill, InteractionInputs.DROP_ITEM, levels, costs);
        this.champions = champions;
        this.effects = effects;
        this.state = state;
        addStartCondition(drops.weaponDropped());
    }

    @Override
    protected boolean firesUseEvent() {
        return true; // a toggle is used like an active skill
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Location playerLocation = player.getLocation();
        final Optional<Location> closest = Surfaces.getClosestSurfaceBelow(playerLocation, 10.0);
        final Location center = closest.orElse(playerLocation);
        if (closest.isPresent()) {
            center.add(0, 1, 0); // Move up one block to be above the surface
        }
        center.setYaw(playerLocation.getYaw());
        center.setPitch(0);

        final double radius = skill.getRadius(level);
        final int durationTicks = (int) Math.round(skill.getDuration(level) * 20);
        final int pulseTicks = Math.max(1, (int) Math.round(skill.getPulseInterval() * 20));

        new SoundEffect("betterpvp", "game.domination.point_lost", 0f).play(center);
        new SoundEffect("minecraft", "item.mace.smash_ground_heavy", 1f).play(center);

        final BlockDisplay banner = center.getWorld().spawn(center.clone(), BlockDisplay.class, spawned -> {
            final BlockData data = Material.BLACK_BANNER.createBlockData();
            spawned.setBlock(data);
            spawned.setPersistent(false);

            // Starts buried, so the interpolation below reads as the banner being driven up out of the dirt
            Transformation transformation = spawned.getTransformation();
            transformation.getScale().set(1.2f);
            transformation.getTranslation().set(
                    -0.5 * transformation.getScale().x(),
                    -1.8f,
                    -0.5f * transformation.getScale().z()
            );
            spawned.setTransformation(transformation);
        });

        UtilServer.runTaskLater(champions, () -> {
            if (!banner.isValid()) return;
            banner.setInterpolationDelay(0);
            banner.setInterpolationDuration(skill.getEmergeTicks());

            Transformation transformation = banner.getTransformation();
            transformation.getTranslation().set(
                    -0.5f * transformation.getScale().x(),
                    0f,
                    -0.5f * transformation.getScale().z()
            );
            banner.setTransformation(transformation);
        }, 1L);

        new BukkitRunnable() {

            private int ticks;

            @Override
            public void run() {
                if (ticks > durationTicks || !player.isOnline() || player.isDead()) {
                    banner.remove();
                    cancel();
                    return;
                }

                final Collection<Player> receivers = center.getNearbyPlayers(48);
                drawRing(center, radius, receivers, Particle.INFESTED);
                buff(player, center, radius);

                if (ticks % pulseTicks == 0) {
                    pulse(center, radius, receivers);
                }

                ticks++;
            }
        }.runTaskTimer(champions, 0L, 1L);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Refreshes the aura on everyone standing inside the ring. The buff is re-applied every tick with a
     * short lifetime so that walking out of the radius drops it almost immediately.
     */
    private void buff(Player player, Location center, double radius) {
        for (Player ally : UtilPlayer.getNearbyAllies(player, center, radius)) {
            hold(ally);
        }

        final Location location = player.getLocation();
        if (location.getWorld().equals(center.getWorld()) && location.distanceSquared(center) <= radius * radius) {
            hold(player);
        }
    }

    void hold(Player player) {
        effects.addEffect(player, player, EffectTypes.RESISTANCE, skill.getName(), skill.getResistanceStrength(), 80L, true, false);
        state.set(player.getUniqueId(), BUFFED, true, Duration.ofMillis(400L));

        Particle.ENCHANTED_HIT.builder()
                .location(player.getLocation().add(0, 1, 0))
                .offset(0.4, 0.6, 0.4)
                .count(2)
                .speed(0)
                .receivers(48)
                .spawn();
    }

    /**
     * The heartbeat of the banner — a horn, a puff of dust off the pole, and a shockwave that races out
     * to the edge of the radius so everyone can read how far the aura reaches.
     */
    private void pulse(Location center, double radius, Collection<Player> receivers) {
        new SoundEffect("betterpvp", "mob.goblin.shaman_doppelganger", 1f, 0.5f).play(center);

        Particle.DUST_PILLAR.builder()
                .location(center.clone().add(0, 0.2, 0))
                .data(Material.BLACK_CONCRETE.createBlockData())
                .offset(0.5, 0.4, 0.5)
                .count(100)
                .speed(0.02)
                .receivers(receivers)
                .spawn();

        new BukkitRunnable() {

            private double current = 0.5;

            @Override
            public void run() {
                if (current >= radius) {
                    cancel();
                    return;
                }

                drawRing(center, current, receivers, Particle.WAX_OFF);
                current += radius / 5;
            }
        }.runTaskTimer(champions, 0L, 1L);
    }

    private void drawRing(Location center, double radius, Collection<Player> receivers, Particle particle) {
        double offset = Math.random() * 45;
        for (int degree = 0; degree < 360; degree += 8) {
            final double radians = Math.toRadians(degree + offset);
            final Location point = center.clone().add(Math.cos(radians) * radius, 0.15, Math.sin(radians) * radius);
            particle.builder()
                    .location(point)
                    .count(1)
                    .speed(0)
                    .receivers(receivers)
                    .spawn();
        }
    }

    /** Anyone in a rally ring, Rally or not, takes no knockback (see the class comment for why this is a listener). */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(DamageEvent event) {
        if (event.isCancelled()) return;
        if (!(event.getDamagee() instanceof Player damagee)) return;
        if (state.get(damagee.getUniqueId(), BUFFED).isEmpty()) return;

        event.setKnockback(false);

        final Location location = damagee.getLocation().add(0, 1, 0);
        new SoundEffect("betterpvp", "mob.fallen_knight.swordclash", 1f).play(location);
        Particle.ENCHANTED_HIT.builder()
                .location(location)
                .offset(0.4, 0.4, 0.4)
                .count(12)
                .speed(0)
                .receivers(48)
                .spawn();
    }
}
