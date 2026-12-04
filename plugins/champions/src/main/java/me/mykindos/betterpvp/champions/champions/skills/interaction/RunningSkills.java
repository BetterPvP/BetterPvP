package me.mykindos.betterpvp.champions.champions.skills.interaction;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteraction;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Which skills a player has running on interactions right now, read from core's {@link ActiveInteractionTracker}. The
 * UI reads a running skill from here instead of from the skill's own maps: the charge action bar its
 * {@link SkillInteraction#CHARGE}, and the channel shield its {@link SkillInteraction#blockingItem}.
 */
@Singleton
public class RunningSkills {

    private final ActiveInteractionTracker tracker;

    @Inject
    RunningSkills(ActiveInteractionTracker tracker) {
        this.tracker = tracker;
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
     * @return what the player blocks with while the skill runs, or null if it isn't running or shows nothing
     */
    public @Nullable ItemStack blockingItem(@NotNull Player player, @NotNull IChampionsSkill skill) {
        return find(player, skill)
                .map(active -> ((SkillInteraction<?>) active.getInteraction()).blockingItem(player, active.getContext()))
                .orElse(null);
    }
}
