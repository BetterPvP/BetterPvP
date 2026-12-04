package me.mykindos.betterpvp.champions.champions.skills.interaction;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteraction;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Which skills a player has running on interactions right now, read from core's {@link ActiveInteractionTracker}. The
 * UI reads a running skill from here instead of from the skill's own maps: the charge action bar its
 * {@link SkillInteraction#CHARGE}, and the channel shield its {@link SkillInteraction#blockingItem}.
 */
@Singleton
public class RunningSkills {

    private final ActiveInteractionTracker tracker;
    private final Provider<Set<SkillInteraction<?>>> interactions;
    private volatile Map<IChampionsSkill, SkillInteraction<?>> bound;

    /**
     * The bound interactions come through a provider: interactions read running skills, so taking the set directly
     * would be a cycle.
     */
    @Inject
    RunningSkills(ActiveInteractionTracker tracker, Provider<Set<SkillInteraction<?>>> interactions) {
        this.tracker = tracker;
        this.interactions = interactions;
    }

    private @NotNull Map<IChampionsSkill, SkillInteraction<?>> bound() {
        Map<IChampionsSkill, SkillInteraction<?>> result = bound;
        if (result == null) {
            final Map<IChampionsSkill, SkillInteraction<?>> bySkill = new HashMap<>();
            interactions.get().forEach(interaction -> bySkill.put(interaction.getSkill(), interaction));
            result = Map.copyOf(bySkill);
            bound = result;
        }
        return result;
    }

    /**
     * @return the player's running execution of the skill's own interaction, if any
     */
    public @NotNull Optional<ActiveInteraction> find(@NotNull Player player, @NotNull IChampionsSkill skill) {
        for (ActiveInteraction active : tracker.getActiveInteractions().values()) {
            if (active.getActorId().equals(player.getUniqueId())
                    && active.getInteraction() instanceof SkillInteraction<?> interaction
                    && interaction.getSkill() == skill) {
                return Optional.of(active);
            }
        }
        return Optional.empty();
    }

    /**
     * @return the charge of the player's running execution of the skill, or null if it isn't charging
     */
    public @Nullable ChargeData charge(@NotNull Player player, @NotNull IChampionsSkill skill) {
        return find(player, skill).flatMap(active -> active.getContext().get(SkillInteraction.CHARGE)).orElse(null);
    }

    /**
     * @return what the player blocks with: while the skill runs, what its execution shows; otherwise what its bound
     * interaction shows when idle; null for nothing
     */
    public @Nullable ItemStack blockingItem(@NotNull Player player, @NotNull IChampionsSkill skill) {
        final Optional<ActiveInteraction> running = find(player, skill);
        if (running.isPresent()) {
            final ActiveInteraction active = running.get();
            return ((SkillInteraction<?>) active.getInteraction()).blockingItem(player, active.getContext());
        }
        final SkillInteraction<?> interaction = bound().get(skill);
        return interaction == null ? null : interaction.idleBlockingItem(player);
    }

    /**
     * @return the context of the player's running execution of the skill, if any
     */
    public @NotNull Optional<InteractionContext> context(@NotNull Player player, @NotNull IChampionsSkill skill) {
        return find(player, skill).map(ActiveInteraction::getContext);
    }
}
