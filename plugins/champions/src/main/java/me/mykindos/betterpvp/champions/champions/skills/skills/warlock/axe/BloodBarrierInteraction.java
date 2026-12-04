package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.HealthSacrifice;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.bloodeffects.BloodCircleEffect;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.math.VectorLine;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Blood Barrier, on right click with an axe: the warlock and the allies around them take less damage from their next
 * few hits, for a while, paid in health, more for each ally reached. The listener skill's {@code canUse}, which
 * refused a use that would leave the warlock at 1 health or less, is {@link #beforeCosts}.
 * <p>
 * <b>Why this is still a listener.</b> The barrier is on the allies too, and they don't have Blood Barrier, so no chain
 * of theirs carries it: the damage reduction, its expiry and its particles are handlers over the barriers handed out,
 * as before. A barrier ends on death, on quit, when its hits or time run out, and when its holder changes role.
 */
@Singleton
public class BloodBarrierInteraction extends SkillInteraction<BloodBarrier> implements Listener {

    private final Map<UUID, ShieldData> shields = new HashMap<>();
    private final Champions champions;
    private final ChampionsManager championsManager;

    @Inject
    BloodBarrierInteraction(BloodBarrier skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                            ChampionsManager championsManager) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.championsManager = championsManager;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return HealthSacrifice.refuse(player, skill, level, skill.getHealthReduction(level));
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        double healthReduction = skill.getHealthReduction(level);
        final double range = skill.stat(player, SkillStat.RADIUS, skill.getRange(level));
        final long duration = (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 2.0f, 1.0f);

        Role playerRole = championsManager.getRoles().getRole(player).orElse(null);
        shields.put(player.getUniqueId(), new ShieldData(duration, skill.numAttacksToReduce(level), skill.getDamageReduction(level), playerRole));
        for (Player ally : UtilPlayer.getNearbyAllies(player, player.getLocation(), range)) {
            if (player.getHealth() - (healthReduction + skill.getHealthReductionPerPlayerAffected(level)) < 1) {
                break;
            }

            Role allyRole = championsManager.getRoles().getRole(ally).orElse(null);
            shields.put(ally.getUniqueId(), new ShieldData(duration, skill.numAttacksToReduce(level), skill.getDamageReduction(level), allyRole));
            healthReduction += skill.getHealthReductionPerPlayerAffected(level);
        }

        UtilPlayer.slowHealth(champions, player, -healthReduction, 5, false);

        BloodCircleEffect.runEffect(player.getLocation().add(new Vector(0, 0.1, 0)), range, Color.fromRGB(255, 0, 0), Color.fromRGB(255, 100, 0));

        // Create icon
        final Location cp = player.getLocation().add(new Vector(0, 0.1, 0));
        final Collection<Player> receivers = cp.getWorld().getNearbyPlayers(cp, 48);
        double step = 0.15;
        int sides = 6;
        double in = 2;
        double rad = range * 0.5;
        for (double r = rad; r <= 2 * rad; r *= 1.5) {
            for (int i = 0; i < sides; i++) {
                Location l1 = new Location(cp.getWorld(), cp.getX() + (r - in) * (Math.sin(Math.toRadians(360.0 / sides * (i)))), cp.getY(), cp.getZ() + (r - in) * (Math.cos(Math.toRadians(360.0 / sides * (i)))));
                Location l2 = new Location(cp.getWorld(), cp.getX() + (r - in) * (Math.sin(Math.toRadians(360.0 / sides * (i + 1)))), cp.getY(), cp.getZ() + (r - in) * (Math.cos(Math.toRadians(360.0 / sides * (i + 1)))));
                for (Location l : VectorLine.withStepSize(l1, l2, step).toLocations()) {
                    Particle.DUST_COLOR_TRANSITION.builder()
                            .colorTransition(255, 255, 0, 255, 100, 0)
                            .location(l)
                            .receivers(receivers)
                            .spawn();
                }
            }
        }
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return whether the player has a barrier up
     */
    boolean shielded(@NotNull Player player) {
        return shields.containsKey(player.getUniqueId());
    }

    @EventHandler
    public void removeOnDeath(PlayerDeathEvent event) {
        shields.remove(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(DamageEvent event) {
        if (event.getDamagee() instanceof Player player) {
            ShieldData shieldData = shields.get(player.getUniqueId());
            if (shieldData != null) {
                event.addModifier(new SkillDamageModifier.Multiplier(skill, (1 - shieldData.damageReduction)));
                shieldData.count--;
            }
        }
    }

    @UpdateEvent
    public void update() {
        if (shields.isEmpty()) return;
        shields.entrySet().removeIf(entry -> {
            if (entry.getValue().count <= 0) {
                return true;
            }

            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) return true;

            if (entry.getValue().endTime - System.currentTimeMillis() <= 0) {
                UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.warlock.blood-barrier.expired");
                return true;
            }

            // They swapped roles, remove the barrier
            return championsManager.getRoles().getRole(player).orElse(null) != entry.getValue().role;
        });

        shields.forEach((key, value) -> {
            Player player = Bukkit.getPlayer(key);
            if (player != null) {
                double oX = Math.sin(player.getTicksLived() / 10d);
                double oZ = Math.cos(player.getTicksLived() / 10d);
                Particle.DUST.builder().location(player.getLocation().add(oX, 0.7, oZ)).speed(0).color(200, 0, 0).receivers(30).spawn();
            }
        });
    }

    private static final class ShieldData {

        private final long endTime;
        private int count;
        private final double damageReduction;
        private final Role role;

        private ShieldData(long length, int count, double damageReduction, Role role) {
            this.endTime = System.currentTimeMillis() + length;
            this.count = count;
            this.damageReduction = damageReduction;
            this.role = role;
        }
    }
}
