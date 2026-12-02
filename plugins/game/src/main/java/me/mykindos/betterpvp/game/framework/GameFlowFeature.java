package me.mykindos.betterpvp.game.framework;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.game.framework.listener.state.EndingStateHandler;
import me.mykindos.betterpvp.game.framework.listener.state.GameMapHandler;
import me.mykindos.betterpvp.game.framework.listener.state.GameMapStatWrappedListener;
import me.mykindos.betterpvp.game.framework.listener.state.GameStartHandler;
import me.mykindos.betterpvp.game.framework.listener.state.GameStatListener;
import me.mykindos.betterpvp.game.framework.listener.state.PlayerCapabilitiesHandler;
import me.mykindos.betterpvp.game.framework.listener.state.TransitionHandler;
import me.mykindos.betterpvp.game.framework.listener.team.TeamBalancerHandler;
import me.mykindos.betterpvp.game.framework.listener.team.TeamDamageListener;
import me.mykindos.betterpvp.game.framework.listener.team.TeamJoinQuitListener;
import me.mykindos.betterpvp.game.framework.listener.world.WorldListener;
import me.mykindos.betterpvp.game.framework.model.attribute.GameAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.GameAttributeConfigLoader;
import me.mykindos.betterpvp.game.framework.model.attribute.GameAttributeManager;
import me.mykindos.betterpvp.game.framework.model.attribute.global.CurrentMapAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.global.StartPausedAttribute;
import me.mykindos.betterpvp.game.framework.model.attribute.global.StartingCountdownAttribute;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Choosing a game and map, moving through the game states, teams, stats and the attributes that tune a game.
 */
public final class GameFlowFeature implements Feature {

    private final List<Listener> listeners;
    private final GameAttributeManager attributeManager;
    private final List<GameAttribute<?>> globalAttributes;

    // Handlers join the state machine as they are built, and the first four have to run in this order
    @Inject
    GameFlowFeature(GameRegistry gameRegistry,
            GameMapHandler gameMapHandler,
            TransitionHandler transitionHandler,
            TeamBalancerHandler teamBalancerHandler,
            GameAttributeManager attributeManager,
            GameAttributeConfigLoader attributeConfigLoader,
            GameStartHandler gameStartHandler,
            EndingStateHandler endingStateHandler,
            PlayerCapabilitiesHandler playerCapabilitiesHandler,
            GameStatListener gameStatListener,
            GameMapStatWrappedListener gameMapStatWrappedListener,
            TeamDamageListener teamDamageListener,
            TeamJoinQuitListener teamJoinQuitListener,
            WorldListener worldListener,
            StartingCountdownAttribute startingCountdownAttribute,
            StartPausedAttribute startPausedAttribute,
            CurrentMapAttribute currentMapAttribute) {
        // The map, ending and capabilities handlers hook the state machine when built, so taking them is all they need
        this.listeners = List.of(gameRegistry, transitionHandler, teamBalancerHandler, attributeManager,
                attributeConfigLoader, gameStartHandler, gameStatListener, gameMapStatWrappedListener,
                teamDamageListener, teamJoinQuitListener, worldListener);
        this.attributeManager = attributeManager;
        this.globalAttributes = List.of(startingCountdownAttribute, startPausedAttribute, currentMapAttribute);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public void enable() {
        globalAttributes.forEach(attributeManager::registerAttribute);
    }

}
