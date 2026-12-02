package me.mykindos.betterpvp.clans.scene;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.world.content.FactorySpawnPoints;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSelector;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;

import java.util.List;

/**
 * Spawns clans NPCs in the main world at data-points named {@code clans:<type>} (e.g. {@code clans:traveler}).
 */
@Singleton
public class ClansSceneContent {

    private final Clans clans;
    private final ClansSceneObjectFactory npcFactory;
    private final SceneObjectFactoryManager npcFactoryManager;
    private final WorldContentService contentService;

    @Inject
    ClansSceneContent(Clans clans, ClansSceneObjectFactory npcFactory, SceneObjectFactoryManager npcFactoryManager,
                      WorldContentService contentService) {
        this.clans = clans;
        this.npcFactory = npcFactory;
        this.npcFactoryManager = npcFactoryManager;
        this.contentService = contentService;
    }

    /**
     * Registers the Clans NPC factory, so {@code /npc spawn clans <type>} works, and adds its spawn points to the main
     * world's content.
     */
    void register() {
        npcFactoryManager.addObject("clans", npcFactory);
        final FactorySpawnPoints points = new FactorySpawnPoints("clans", npcFactory);
        contentService.register(clans, new WorldContentBinding(WorldSelector.named(BPvPWorld.MAIN_WORLD_NAME),
                () -> List.of(points)).withRequiresModels(true));
    }
}
