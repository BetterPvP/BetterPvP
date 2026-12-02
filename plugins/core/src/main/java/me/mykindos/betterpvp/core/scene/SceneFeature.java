package me.mykindos.betterpvp.core.scene;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.scene.command.NPCCommand;
import me.mykindos.betterpvp.core.scene.controller.SceneMaterializationController;
import me.mykindos.betterpvp.core.scene.controller.SceneObjectCleanupListener;
import me.mykindos.betterpvp.core.scene.controller.SceneTicker;
import me.mykindos.betterpvp.core.scene.indicator.IndicatorService;
import me.mykindos.betterpvp.core.scene.listener.SceneInteractListener;
import me.mykindos.betterpvp.core.scene.npc.HumanNpcVisibilityListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Scene objects: spawning them with their chunks, ticking them, cleaning them up, interacting with them, their
 * indicators, who sees human NPCs, and /npc.
 */
public final class SceneFeature implements Feature {

    private final SceneMaterializationController materialization;
    private final SceneObjectCleanupListener cleanup;
    private final SceneTicker ticker;
    private final SceneInteractListener interact;
    private final IndicatorService indicators;
    private final HumanNpcVisibilityListener humanNpcVisibility;
    private final NPCCommand npcCommand;

    @Inject
    SceneFeature(SceneMaterializationController materialization, SceneObjectCleanupListener cleanup, SceneTicker ticker,
                 SceneInteractListener interact, IndicatorService indicators,
                 HumanNpcVisibilityListener humanNpcVisibility, NPCCommand npcCommand) {
        this.materialization = materialization;
        this.cleanup = cleanup;
        this.ticker = ticker;
        this.interact = interact;
        this.indicators = indicators;
        this.humanNpcVisibility = humanNpcVisibility;
        this.npcCommand = npcCommand;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(materialization, cleanup, interact, indicators, humanNpcVisibility);
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(ticker);
    }

    @Override
    public Collection<Command> commands() {
        return List.of(npcCommand);
    }
}
