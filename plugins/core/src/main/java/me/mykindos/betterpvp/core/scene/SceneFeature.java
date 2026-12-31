package me.mykindos.betterpvp.core.scene;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.scene.command.NPCCommand;
import me.mykindos.betterpvp.core.scene.controller.SceneMaterializationController;
import me.mykindos.betterpvp.core.scene.controller.SceneObjectCleanupListener;
import me.mykindos.betterpvp.core.scene.controller.SceneTicker;
import me.mykindos.betterpvp.core.scene.indicator.IndicatorService;
import me.mykindos.betterpvp.core.scene.listener.SceneInteractListener;
import me.mykindos.betterpvp.core.scene.npc.HumanNpcVisibilityListener;
import me.mykindos.betterpvp.core.scene.npc.NpcVoiceListener;

/**
 * Scene objects: spawning them with their chunks, ticking them, cleaning them up, interacting with them, their
 * indicators, who sees human NPCs, what NPCs sound like, and /npc.
 */
public final class SceneFeature extends BaseFeature {

    @Inject
    SceneFeature(SceneMaterializationController materialization, SceneObjectCleanupListener cleanup, SceneTicker ticker,
                 SceneInteractListener interact, IndicatorService indicators,
                 HumanNpcVisibilityListener humanNpcVisibility, NpcVoiceListener npcVoices,
                 NPCCommand npcCommand) {
        listen(materialization, cleanup, interact, indicators, humanNpcVisibility, npcVoices);
        tick(ticker);
        command(npcCommand);
    }
}
