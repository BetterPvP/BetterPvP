package me.mykindos.betterpvp.game;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.ChampionsServices;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.listener.state.GameMapHandler;
import me.mykindos.betterpvp.game.framework.listener.state.TransitionHandler;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;

import java.util.Map;

/**
 * Everything the Game plugin builds. The methods below are what objects Game builds by hand may use.
 */
@Singleton
@Component(dependencies = {CoreServices.class, ChampionsServices.class}, modules = GameModule.class)
public interface GameComponent {

    Map<Class<?>, Provider<Feature>> features();

    ServerController serverController();

    PlayerController playerController();

    PlayerListManager playerListManager();

    ClientManager clientManager();

    MapManager mapManager();

    GameMapHandler gameMapHandler();

    TransitionHandler transitionHandler();

    @Component.Factory
    interface Factory {
        GameComponent create(@BindsInstance GamePlugin plugin, CoreServices core, ChampionsServices champions);
    }

}
