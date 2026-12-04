package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.data.RecallData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.math.VectorLine;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;

/**
 * Recall, on dropping a weapon: go back to where the trail starts, a few seconds ago, healing a share of max health.
 * <p>
 * It was a toggle skill, used through {@code PlayerUseToggleSkillEvent}. It now fires the same use event as every
 * active skill on interactions, so its gates, costs and "used" message are unchanged. Its {@code canUse} refused a
 * player without a trail; that is a start condition. The trail was pushed by an updater every 200 ms; it is now a
 * background interaction on the tick input that acts every fourth tick. How far back the trail reaches goes through
 * the stat lookup (duration), and so does the healing.
 */
@Singleton
public class RecallInteraction extends SkillInteraction<Recall> {

    private static final int MARKER_TICKS = (int) (Recall.MARKER_MILLIS / 50);

    private final ActorStateStore state;
    private final ClientManager clients;
    private final List<SkillInteraction<Recall>> background;

    @Inject
    RecallInteraction(Recall skill, SkillLevelService levels, SkillCosts costs, ToggleDrops drops,
                      ActorStateStore state, ClientManager clients) {
        super(skill, InteractionInputs.DROP_ITEM, levels, costs);
        this.state = state;
        this.clients = clients;
        this.background = List.of(new Trail());
        addStartCondition(drops.weaponDropped());
        addStartCondition((actor, context) -> state.get(actor.getEntity().getUniqueId(), Recall.TRAIL).isPresent()
                ? ConditionResult.success() : ConditionResult.fail());
    }

    @Override
    public @NotNull List<SkillInteraction<Recall>> getBackground() {
        return background;
    }

    @Override
    protected boolean firesUseEvent() {
        return true; // a toggle is used like an active skill
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final RecallData recallData = state.get(player.getUniqueId(), Recall.TRAIL).orElse(null);
        if (recallData == null) {
            return InteractionResult.Success.ADVANCE;
        }
        recall(player, level, recallData);
        return InteractionResult.Success.ADVANCE;
    }

    void recall(Player player, int level, RecallData recallData) {
        final LinkedList<Location> markers = recallData.getMarkers();
        markers.removeIf(location -> !location.getWorld().equals(player.getWorld()) || player.getLocation().distance(location) > 50);

        if (markers.isEmpty()) {
            markers.add(player.getLocation()); // Teleport them to self if they have no markers
        }

        // Teleport Logic
        Location teleportLocation = markers.getLast();
        player.teleportAsync(teleportLocation).thenAccept(result -> player.setFallDistance(0));

        // Heal Logic
        double heal = skill.stat(player, SkillStat.HEALING, UtilPlayer.getMaxHealth(player) * skill.getPercentHealthRecovered(level));

        double actualHeal = UtilEntity.health(player, heal);
        clients.search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_RECALL, actualHeal);

        // Cues
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 2.0F, 2.0F);
        teleportLocation.getWorld().playSound(teleportLocation, Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 2.0F, 2.0F);

        final ListIterator<Location> iterator = markers.listIterator();
        Location particleLocation = iterator.next(); // Start location - we know it exists
        while (iterator.hasNext()) {
            final Location next = iterator.next();

            final VectorLine line = VectorLine.withStepSize(particleLocation, next, 0.2);
            for (Location location : line.toLocations()) {
                Particle.WITCH.builder()
                        .offset(0, 0.3, 0)
                        .location(location)
                        .receivers(60, true)
                        .speed(0)
                        .count(3)
                        .spawn();
            }

            particleLocation = next;
        }

        markers.clear();
    }

    /** Adds where the player is now to their trail, keeping as many markers as the duration covers. */
    void mark(Player player, int level) {
        state.get(player.getUniqueId(), Recall.TRAIL).ifPresent(trail -> trail.push(player.getLocation(),
                skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) / (Recall.MARKER_MILLIS / 1000d)));
    }

    /** Lays the trail, every 200 ms as the listener's updater did. */
    private final class Trail extends SkillInteraction<Recall> {

        private Trail() {
            super(RecallInteraction.this.skill, InteractionInputs.TICK, RecallInteraction.this.levels,
                    RecallInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % MARKER_TICKS == 0) {
                mark(player, level);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
