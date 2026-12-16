package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.location.Teleports;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Blink, on right click with an axe: teleport forward, and right click again within the deblink time to go back.
 * <p>
 * The listener skill hid the deblink in {@code canUse}: it ran after every gate but before the cooldown, and refused
 * the use. Here it is {@link #beforeCosts}, the same step. Being suffocated within half a second of a blink forces a
 * deblink; that was a damage listener and is now a background interaction on damage taken, at the same priority.
 * Where the player blinked from, and when, are kept in the actor scope.
 */
@Singleton
public class BlinkInteraction extends SkillInteraction<Blink> {

    /** When the player last blinked. */
    static final ActorKey<Long> BLINK_TIME = ActorKey.of("blink:time");

    /** Where the player blinked from, until they deblink. */
    static final ActorKey<Location> ORIGIN = ActorKey.of("blink:origin");

    private final Champions champions;
    private final TeleportRules teleportRules;
    private final CooldownManager cooldowns;
    private final ActorStateStore state;
    private final List<SkillInteraction<Blink>> background;

    @Inject
    BlinkInteraction(Blink skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                     TeleportRules teleportRules, CooldownManager cooldowns, ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.teleportRules = teleportRules;
        this.cooldowns = cooldowns;
        this.state = state;
        this.background = List.of(new Suffocation());
    }

    @Override
    public @NotNull List<SkillInteraction<Blink>> getBackground() {
        return background;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        final Long blinkTime = state.get(player.getUniqueId(), BLINK_TIME).orElse(null);
        if (state.get(player.getUniqueId(), ORIGIN).isPresent() && blinkTime != null
                && !UtilTime.elapsed(blinkTime, skill.getDeblinkTime(level) * 1000L)) {
            deblink(player, false);
            return InteractionResult.Success.ADVANCE;
        }
        return null;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        double maxDistance = skill.stat(player, SkillStat.RANGE, skill.getMaxTravelDistance(level));
        final Location origin = player.getLocation();
        Teleports.teleportForward(teleportRules, player, maxDistance, false, success -> {
            if (!Boolean.TRUE.equals(success)) {
                return;
            }

            final Location lineStart = origin.add(0.0, player.getHeight() / 2, 0.0);
            final Location lineEnd = player.getLocation().clone().add(0.0, player.getHeight() / 2, 0.0);
            drawBlinkLine(lineStart, lineEnd);

            state.set(player.getUniqueId(), BLINK_TIME, System.currentTimeMillis());
            state.set(player.getUniqueId(), ORIGIN, origin);

            cooldowns.use(player, "Deblink", 0.25, false);
            player.getWorld().playEffect(origin, Effect.BLAZE_SHOOT, 0);
            player.getWorld().playEffect(lineEnd, Effect.BLAZE_SHOOT, 0);
        });
        return InteractionResult.Success.ADVANCE;
    }

    void deblink(Player player, boolean force) {
        UtilServer.runTaskLater(champions, () -> {
            if (!cooldowns.hasCooldown(player, "Deblink") || force) {

                if (!force) {
                    UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.blink.deblink", Translations.component("champions.skill.assassin.blink.deblink-name", Component.text(String.valueOf(levels.getEffectiveLevel(player, skill)))).color(NamedTextColor.GREEN));
                } else {
                    UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.blink.invalid-location");
                    cooldowns.removeCooldown(player, "Blink", true);
                    cooldowns.use(player, "Blink", 2, true);
                }

                Location target = state.remove(player.getUniqueId(), ORIGIN).orElse(null);
                if (target == null) return;

                float currentYaw = player.getLocation().getYaw();
                float currentPitch = player.getLocation().getPitch();

                drawBlinkLine(player.getLocation(), target);

                target.setYaw(currentYaw);
                target.setPitch(currentPitch);

                player.teleport(target);
                player.setFallDistance(0);
                player.getWorld().playEffect(player.getLocation(), Effect.BLAZE_SHOOT, 0);
            }
        }, 1);
    }

    private void drawBlinkLine(Location from, Location to) {
        World world = from.getWorld();
        double distance = from.distance(to);
        Vector vector = to.toVector().subtract(from.toVector()).normalize().multiply(0.1);
        Location location = from.clone();

        for (double length = 0; length < distance; length += 0.1) {
            world.spawnParticle(Particle.LARGE_SMOKE, location, 0, 0, 0, 0, 0);
            location.add(vector);
        }
    }

    /** Suffocating within half a second of a blink, the player was blinked into a wall: send them back. */
    private final class Suffocation extends SkillInteraction<Blink> {

        private Suffocation() {
            super(BlinkInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_NORMAL, BlinkInteraction.this.levels,
                    BlinkInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event == null || event.getBukkitCause() != DamageCause.SUFFOCATION || event.getDamager() == null) {
                return InteractionResult.Success.ADVANCE;
            }
            final Long blinkTime = state.get(player.getUniqueId(), BLINK_TIME).orElse(null);
            if (blinkTime != null && !UtilTime.elapsed(blinkTime, 500)) {
                deblink(player, true);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
