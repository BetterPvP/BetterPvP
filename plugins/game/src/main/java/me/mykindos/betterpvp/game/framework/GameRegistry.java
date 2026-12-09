package me.mykindos.betterpvp.game.framework;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.event.GameChangeEvent;
import me.mykindos.betterpvp.game.framework.event.PreGameChangeEvent;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.ctf.CaptureTheFlag;
import me.mykindos.betterpvp.game.impl.ctf.CtfMatch;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.DominationMatch;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The games this server can play. A game's match is built when the game is chosen, its listeners are registered
 * while it is in game, and the match is dropped when the next game is chosen.
 */
@CustomLog
@Singleton
public class GameRegistry implements Listener {

    // Each game and the id its per-game config file is named after
    private final Map<AbstractGame<?, ?>, String> registeredGames = new LinkedHashMap<>();
    private final List<Listener> activeListeners = new ArrayList<>();

    private final GamePlugin plugin;
    private final ServerController serverController;

    @Inject
    GameRegistry(GamePlugin plugin, ServerController serverController, CtfMatch.Factory ctfMatches,
                 DominationMatch.Factory dominationMatches, Provider<PlayerListManager> playerListManager,
                 ClientManager clientManager) {
        this.plugin = plugin;
        this.serverController = serverController;

        for (GameState state : GameState.values()) {
            serverController.getStateMachine().addEnterHandler(state, oldState -> handleStateChange(state, oldState));
        }

        registeredGames.put(new CaptureTheFlag(ctfMatches, playerListManager, clientManager), "CTF");
        registeredGames.put(new Domination(dominationMatches, playerListManager, clientManager), "DOM");
    }

    public Set<AbstractGame<?, ?>> getRegisteredGames() {
        return Collections.unmodifiableSet(registeredGames.keySet());
    }

    /**
     * @return the game's id, or null if the game is not registered here
     */
    public @Nullable String getId(AbstractGame<?, ?> game) {
        return registeredGames.get(game);
    }

    private void handleStateChange(GameState newState, GameState oldState) {
        if (newState == GameState.IN_GAME && oldState != GameState.IN_GAME) {
            enterGame();
        } else if (oldState == GameState.IN_GAME && newState != GameState.IN_GAME) {
            exitGame();
        }
    }

    // A game always leaves IN_GAME before the next is chosen, so only the match is left to drop here
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreGameChange(PreGameChangeEvent event) {
        final AbstractGame<?, ?> oldGame = event.getOldGame();
        if (oldGame != null && registeredGames.containsKey(oldGame)) {
            oldGame.endMatch();
        }
    }

    // LOWEST, so the match's attributes exist before other handlers of this event read them
    @EventHandler(priority = EventPriority.LOWEST)
    public void onGameChange(GameChangeEvent event) {
        final AbstractGame<?, ?> newGame = event.getNewGame();
        if (newGame == null) {
            return;
        }
        if (!registeredGames.containsKey(newGame)) {
            log.warn("No match registered for game: {}", newGame.getClass().getSimpleName()).submit();
            return;
        }

        newGame.startMatch();
        log.info("Match built for game: {}", newGame.getClass().getSimpleName()).submit();
    }

    private void enterGame() {
        final AbstractGame<?, ?> currentGame = serverController.getCurrentGame();
        if (currentGame == null) {
            log.warn("Entered game but no game is set").submit();
            return;
        }

        currentGame.setup();
        for (Listener listener : currentGame.match().listeners()) {
            plugin.getServer().getPluginManager().registerEvents(listener, plugin);
            activeListeners.add(listener);
        }
        log.info("Game entered: {}", currentGame.getClass().getSimpleName()).submit();
    }

    private void exitGame() {
        final AbstractGame<?, ?> currentGame = serverController.getCurrentGame();
        if (currentGame == null) {
            log.warn("Exited game but no game was set").submit();
            return;
        }

        activeListeners.forEach(HandlerList::unregisterAll);
        activeListeners.clear();
        currentGame.tearDown();
        log.info("Game exited").submit();
    }

}
