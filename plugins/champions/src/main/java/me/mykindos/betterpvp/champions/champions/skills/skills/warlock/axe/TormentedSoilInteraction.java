package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.HealthSacrifice;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;

/**
 * Tormented Soil, on right click with an axe: the warlock pays health to curse the ground beneath them for a few
 * seconds, and enemies standing on it take more damage from every source. The listener skill's {@code canUse}, which
 * refused a use that would leave the warlock at 1 health or less, is {@link #beforeCosts}.
 * <p>
 * <b>Why this is still a listener.</b> The cursed ground outlives the click and acts on every damage event to anyone
 * standing in it, from anyone; that is no input of the warlock's. The fields are kept here, each with the radius and
 * duration it was cast with, and the damage handler and the particle loop run over them as before.
 */
@Singleton
public class TormentedSoilInteraction extends SkillInteraction<TormentedSoil> implements Listener {

    private final List<Torment> torments = new ArrayList<>();
    private final Champions champions;

    /**
     * One cursed field.
     *
     * @param range    its radius
     * @param duration how long it lasts, in millis
     */
    record Torment(@NotNull Player caster, @NotNull Location location, int level, double range, long duration,
                   long castTime) {
    }

    @Inject
    TormentedSoilInteraction(TormentedSoil skill, SkillLevelService levels, SkillCosts costs, Champions champions) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return HealthSacrifice.refuse(player, skill, level, skill.getHealthReduction(level));
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        double healthReduction = skill.getHealthReduction(level);
        UtilPlayer.slowHealth(champions, player, -healthReduction, 5, false);

        Location loc = player.getLocation().clone();
        if (!BlockKinds.solid(loc.getBlock())) {
            for (int i = 0; i < 10; i++) {
                loc.subtract(0, 1, 0);
                if (BlockKinds.solid(loc.getBlock())) {
                    break;
                }
            }
        }
        torments.add(new Torment(player, loc.add(0, 0.5, 0), level,
                skill.stat(player, SkillStat.RADIUS, skill.getRange(level)),
                (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000),
                System.currentTimeMillis()));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, 2f, 1.3f);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return the fields in play
     */
    @NotNull List<Torment> torments() {
        return torments;
    }

    @EventHandler
    public void onDamage(DamageEvent event) {
        for (Torment torment : torments) {
            if (!torment.location().getWorld().equals(event.getDamagee().getLocation().getWorld())) {
                continue;
            }
            for (LivingEntity target : UtilEntity.getNearbyEnemies(torment.caster(), torment.location(), torment.range())) {
                if (target.equals(event.getDamagee())) {
                    final double damage = 1 + skill.getDamageIncrease(torment.level());
                    event.addModifier(new SkillDamageModifier.Multiplier(skill, damage));
                    return;
                }
            }
        }
    }

    @UpdateEvent(delay = 500)
    public void onUpdate() {
        ListIterator<Torment> it = torments.listIterator();
        while (it.hasNext()) {
            Torment torment = it.next();

            if (UtilTime.elapsed(torment.castTime(), torment.duration())) {
                it.remove();
                continue;
            }

            final int particleRadius = 30;
            final double size = torment.range();
            final int particles = 50;
            final int teamColor = 5;

            final List<KeyValue<Player, EntityProperty>> nearbyPlayers = UtilPlayer.getNearbyPlayers(torment.caster(), torment.location(), particleRadius, EntityProperty.ALL);

            final List<Player> enemies = nearbyPlayers.stream()
                    .filter(kv -> kv.getValue().equals(EntityProperty.ENEMY))
                    .map(KeyValue::getKey)
                    .toList();
            final List<Player> allies = new ArrayList<>(List.of(torment.caster()));
            allies.addAll(nearbyPlayers.stream()
                    .filter(kv -> kv.getValue().equals(EntityProperty.FRIENDLY))
                    .map(KeyValue::getKey)
                    .toList()
            );
            final Location loc = torment.location().clone();
            for (int i = 0; i < particles; i++) {
                double angle, x, z;
                angle = 2 * Math.PI * i / particles;
                x = Math.cos(angle) * size;
                z = Math.sin(angle) * size;

                loc.add(x, 0, z);

                if (BlockKinds.airFoliage(loc.getBlock()) && !loc.getBlock().isLiquid()) {
                    loc.subtract(0, 1, 0);
                }
                if (BlockKinds.solid(loc.getBlock())) {
                    loc.add(0, 1, 0);
                }

                if (i % teamColor == 0) {
                    // show ally based particles for better identification
                    Particle.DUST.builder().color(Color.RED).location(loc).receivers(enemies).speed(0).spawn();
                    Particle.DUST.builder().color(Color.GREEN).location(loc).receivers(allies).speed(0).spawn();
                } else {
                    Particle.END_ROD.builder().location(loc).receivers(particleRadius).speed(0).spawn();
                }
                loc.subtract(x, 0, z);
            }
        }
    }
}
