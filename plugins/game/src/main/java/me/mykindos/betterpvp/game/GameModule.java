package me.mykindos.betterpvp.game;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.game.command.CommandsFeature;
import me.mykindos.betterpvp.game.framework.GameFlowFeature;
import me.mykindos.betterpvp.game.framework.listener.npc.LobbyFeature;
import me.mykindos.betterpvp.game.framework.listener.player.PlayersFeature;
import me.mykindos.betterpvp.game.framework.listener.state.GameResultsConfig;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayoutConfig;
import me.mykindos.betterpvp.game.framework.model.world.MappedWorld;
import me.mykindos.betterpvp.game.impl.ctf.CtfMatch;
import me.mykindos.betterpvp.game.impl.domination.DominationMatch;

/**
 * The features of the Game plugin, its typed configs, and the matches each game builds.
 */
@Module(subcomponents = {CtfMatch.class, DominationMatch.class})
interface GameModule {

    // The game flow comes first: its handlers join the state machine before any other feature's
    @Binds
    @IntoMap
    @ClassKey(GameFlowFeature.class)
    Feature gameFlow(GameFlowFeature feature);

    @Binds
    @IntoMap
    @ClassKey(PlayersFeature.class)
    Feature players(PlayersFeature feature);

    @Binds
    @IntoMap
    @ClassKey(LobbyFeature.class)
    Feature lobby(LobbyFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CommandsFeature.class)
    Feature commands(CommandsFeature feature);

    @Provides
    @Named("Waiting Lobby")
    static MappedWorld waitingLobby(MapManager manager) {
        return manager.getWaitingLobby();
    }

    @Provides
    @Singleton
    static TypedConfig<GameResultsConfig> gameResultsConfig(GamePlugin plugin) {
        return TypedConfig.of(plugin, "config", GameResultsConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<HotBarLayoutConfig> hotBarLayoutConfig(GamePlugin plugin) {
        return TypedConfig.of(plugin, "config", HotBarLayoutConfig::read);
    }

}
