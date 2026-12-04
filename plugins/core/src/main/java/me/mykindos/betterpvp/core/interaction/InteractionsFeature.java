package me.mykindos.betterpvp.core.interaction;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.interaction.listener.ActionInputListener;
import me.mykindos.betterpvp.core.interaction.listener.EarlyDamageInputListener;
import me.mykindos.betterpvp.core.interaction.listener.InteractionListener;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.interaction.tracker.HoldTracker;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Item interactions: turning clicks, holds and other inputs into the abilities an item carries, and keeping each
 * player's running interactions and their state.
 */
public final class InteractionsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Object> tickers;

    @Inject
    InteractionsFeature(InteractionListener inputs, InteractionStateManager state, ActiveInteractionTracker active,
                        HoldTracker holds, ActorStateStore actorState, ActionInputListener actions,
                        EarlyDamageInputListener earlyDamage) {
        this.listeners = List.of(inputs, holds, actorState, actions, earlyDamage);
        this.tickers = List.of(state, active, actorState, actions);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Object> tickers() {
        return tickers;
    }
}
