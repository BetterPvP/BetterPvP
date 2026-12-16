package me.mykindos.betterpvp.core.interaction;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.interaction.listener.ActionInputListener;
import me.mykindos.betterpvp.core.interaction.listener.EarlyDamageInputListener;
import me.mykindos.betterpvp.core.interaction.listener.InteractionListener;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.interaction.tracker.HoldTracker;

/**
 * Item interactions: turning clicks, holds and other inputs into the abilities an item carries, and keeping each
 * player's running interactions and their state.
 */
public final class InteractionsFeature extends BaseFeature {

    @Inject
    InteractionsFeature(InteractionListener inputs, InteractionStateManager state, ActiveInteractionTracker active,
                        HoldTracker holds, ActorStateStore actorState, ActionInputListener actions,
                        EarlyDamageInputListener earlyDamage) {
        listen(inputs, holds, actorState, actions, earlyDamage);
        tick(state, active, actorState, actions);
    }
}
