package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.energy.events.EnergyEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.location.Geometry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Siphon: an enemy who stays near the warlock long enough has energy drained into them as a mote that flies back,
 * giving speed and sometimes health. Its listener checked every 250 ms; this runs on the tick input and acts every
 * fifth tick. How long each enemy has stayed is kept in the warlock's actor scope, dropped on death and quit as the
 * skill's map was dropped when it stopped tracking them. The radius goes through {@link SkillStat#RADIUS} and the
 * speed through {@link SkillStat#DURATION}.
 */
@Singleton
public class SiphonInteraction extends SkillInteraction<Siphon> {

    /** How many checks in a row each enemy has been in range. */
    static final ActorKey<Map<UUID, Integer>> STREAKS = ActorKey.of("siphon:streaks");

    /** Ticks between checks: the 250 ms the skill updated at. */
    private static final int PERIOD = (int) (Siphon.SIPHON_UPDATE_DELAY / 50);

    private final Champions champions;
    private final EffectManager effects;
    private final EnergyService energy;
    private final ClientManager clients;
    private final ActorStateStore state;

    @Inject
    SiphonInteraction(Siphon skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                      EffectManager effects, EnergyService energy, ClientManager clients, ActorStateStore state) {
        super(skill, InteractionInputs.TICK, levels, costs);
        this.champions = champions;
        this.effects = effects;
        this.energy = energy;
        this.clients = clients;
        this.state = state;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (Bukkit.getCurrentTick() % PERIOD == 0) {
            check(player, level);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void check(@NotNull Player player, int level) {
        Map<UUID, Integer> enemyDataMap = state.get(player.getUniqueId(), STREAKS).orElse(null);
        if (enemyDataMap == null) {
            enemyDataMap = new HashMap<>();
            state.set(player.getUniqueId(), STREAKS, enemyDataMap);
        }
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        List<LivingEntity> nearbyEnemies = UtilEntity.getNearbyEnemies(player, player.getLocation(), radius);

        // First, remove the enemies that ran away or died
        Iterator<UUID> enemyDataIterator = enemyDataMap.keySet().iterator();
        while (enemyDataIterator.hasNext()) {
            UUID enemyUUID = enemyDataIterator.next();
            Entity entity = Bukkit.getEntity(enemyUUID);

            if (!(entity instanceof LivingEntity enemyAsLivingEnt)) {
                enemyDataIterator.remove();
                continue;
            }

            if (enemyAsLivingEnt.isDead() || !(nearbyEnemies.contains(enemyAsLivingEnt))) {
                enemyDataIterator.remove();
            }
        }

        long requiredUpdates = skill.getRequiredSuccessfulUpdates(level);

        // Handle successful siphons
        for (LivingEntity target : nearbyEnemies) {
            UUID enemyUUID = target.getUniqueId();

            int successfulUpdates = enemyDataMap.getOrDefault(enemyUUID, 0);
            successfulUpdates += 1;

            if (successfulUpdates == requiredUpdates) {
                siphon(player, level, target);
                successfulUpdates = 0;
            }

            enemyDataMap.put(enemyUUID, successfulUpdates);
        }
    }

    void siphon(Player player, int level, LivingEntity target) {
        if (target instanceof Player playerTarget) {
            energy.degenerateEnergy(playerTarget, ((float) skill.getEnergySiphoned(level)), EnergyEvent.Cause.CUSTOM);
        }

        new BukkitRunnable() {
            private final Location position = target.getLocation().add(0, 1, 0);

            @Override
            public void run() {
                Location playerLoc = player.getLocation().clone().add(0, 1, 0);
                Vector v = UtilVelocity.getTrajectory(position, playerLoc);

                if (player.isDead()) {
                    this.cancel();
                    return;
                }

                if (Geometry.getDistance(position, playerLoc) < 1) {
                    if (Math.random() < skill.getRandomSiphonHealthGainChance(level)) {
                        double healthToGain = skill.getHealthGainedOnRandomSiphon(level);
                        double actualHeal = UtilEntity.health(player, healthToGain);
                        clients.search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_SIPHON, actualHeal);
                        UtilMessage.message(player, skill.getName(), "champions.skill.gained-health", Component.text(UtilFormat.formatNumber(healthToGain), NamedTextColor.YELLOW));
                    }

                    long speedDuration = (long) (skill.stat(player, SkillStat.DURATION, skill.getSpeedDuration(level)) * 1000);
                    effects.addEffect(player, EffectTypes.SPEED, skill.getName(), skill.getSpeedStrength(),
                            speedDuration, true);

                    this.cancel();
                    return;
                }

                Particle.END_ROD.builder().location(position).receivers(30).speed(0).spawn();
                v.multiply(0.9);
                position.add(v);
            }
        }.runTaskTimer(champions, 0L, 2);
    }
}
