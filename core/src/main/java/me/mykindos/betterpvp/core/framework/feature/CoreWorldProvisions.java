package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.content.manifest.ManifestPublisher;
import me.mykindos.betterpvp.core.cutscene.CutsceneConfig;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.skip.CutsceneViewStore;
import me.mykindos.betterpvp.core.light.LightManager;
import me.mykindos.betterpvp.core.quest.QuestRegistry;
import me.mykindos.betterpvp.core.quest.conversation.ConversationRegistry;
import me.mykindos.betterpvp.core.scene.behavior.ModelEngineScriptDispatcher;
import me.mykindos.betterpvp.core.scene.effect.SceneEffectRegistry;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.supplycrate.item.CarePackageItem;
import me.mykindos.betterpvp.core.supplycrate.item.RoyalCrateItem;
import me.mykindos.betterpvp.core.world.WorldConfig;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.construction.blueprint.StructureBlueprintItem;
import me.mykindos.betterpvp.core.world.site.NetworkPlacement;
import me.mykindos.betterpvp.core.world.site.Presence;
import me.mykindos.betterpvp.core.world.site.storage.LocalSiteRecordImport;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryService;

/**
 * What {@link CoreComponent} hands out for core's worlds, scenes, quests and their content ({@code world},
 * {@code scene}, {@code quest}, {@code cutscene}, {@code loot}, {@code supplycrate}, {@code content}, {@code light} and
 * {@code sound}) beyond {@link CoreServices}. Only classes Guice still builds ask for these, through the bridge. Each
 * lane adds its provisions here in type-name order, with its typed configs last.
 */
public interface CoreWorldProvisions {

    CameraMarkers cameraMarkers();

    CarePackageItem carePackageItem();

    ConversationRegistry conversationRegistry();

    CutsceneViewStore cutsceneViewStore();

    LightManager lightManager();

    LocalSiteRecordImport localSiteRecordImport();

    ManifestPublisher manifestPublisher();

    ModelEngineScriptDispatcher modelEngineScriptDispatcher();

    NetworkPlacement networkPlacement();

    Presence presence();

    QuestRegistry questRegistry();

    RoyalCrateItem royalCrateItem();

    SceneEffectRegistry sceneEffectRegistry();

    SoundManager soundManager();

    StructureBlueprintItem structureBlueprintItem();

    WorldHandler worldHandler();

    ZoneDiscoveryService zoneDiscoveryService();

    TypedConfig<CutsceneConfig> cutsceneConfig();

    TypedConfig<WorldConfig> worldConfig();

}
