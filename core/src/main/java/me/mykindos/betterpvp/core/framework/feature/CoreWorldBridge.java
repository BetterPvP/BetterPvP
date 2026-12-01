package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.AbstractModule;
import com.google.inject.TypeLiteral;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.content.manifest.ManifestPublisher;
import me.mykindos.betterpvp.core.cutscene.CutsceneConfig;
import me.mykindos.betterpvp.core.cutscene.CutsceneManager;
import me.mykindos.betterpvp.core.cutscene.CutsceneRegistry;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.skip.CutsceneViewStore;
import me.mykindos.betterpvp.core.light.LightManager;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.loot.chest.LootChestManager;
import me.mykindos.betterpvp.core.loot.session.LootSessionController;
import me.mykindos.betterpvp.core.quest.QuestManager;
import me.mykindos.betterpvp.core.quest.QuestRegistry;
import me.mykindos.betterpvp.core.quest.ScopeResolver;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.quest.conversation.ConversationRegistry;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.behavior.ModelEngineScriptDispatcher;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffects;
import me.mykindos.betterpvp.core.scene.effect.SceneEffectRegistry;
import me.mykindos.betterpvp.core.scene.indicator.IndicatorService;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.supplycrate.item.CarePackageItem;
import me.mykindos.betterpvp.core.supplycrate.item.RoyalCrateItem;
import me.mykindos.betterpvp.core.world.WorldConfig;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.FitCheck;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureShapes;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.construction.blueprint.StructureBlueprintItem;
import me.mykindos.betterpvp.core.world.construction.view.StructureViews;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSites;
import me.mykindos.betterpvp.core.world.excursion.Excursions;
import me.mykindos.betterpvp.core.world.schematic.BlockBatchStore;
import me.mykindos.betterpvp.core.world.schematic.SchematicRenderer;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.core.world.schematic.ghost.GhostPreviews;
import me.mykindos.betterpvp.core.world.settler.ProfessionRegistry;
import me.mykindos.betterpvp.core.world.settler.SettlerGenerator;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.settler.TraitRegistry;
import me.mykindos.betterpvp.core.world.settler.crew.CrewRule;
import me.mykindos.betterpvp.core.world.settler.crew.CrewTallies;
import me.mykindos.betterpvp.core.world.settler.morale.MoraleEngine;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerPresence;
import me.mykindos.betterpvp.core.world.settler.recruit.SettlerGrants;
import me.mykindos.betterpvp.core.world.settler.wage.Payroll;
import me.mykindos.betterpvp.core.world.site.NetworkPlacement;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Places;
import me.mykindos.betterpvp.core.world.site.PlayerWhereabouts;
import me.mykindos.betterpvp.core.world.site.Presence;
import me.mykindos.betterpvp.core.world.site.Residency;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteLandings;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import me.mykindos.betterpvp.core.world.site.SiteWorlds;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import me.mykindos.betterpvp.core.world.site.storage.LocalSiteRecordImport;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryService;

/**
 * Hands Guice the instances {@link CoreComponent} builds for core's worlds, scenes, quests and their content
 * ({@code world}, {@code scene}, {@code quest}, {@code cutscene}, {@code loot}, {@code supplycrate}, {@code content},
 * {@code light} and {@code sound}), so a class Guice still builds gets the same one. Each lane adds its bindings here
 * in type-name order, with its typed configs last.
 */
final class CoreWorldBridge extends AbstractModule {

    private final CoreComponent component;

    CoreWorldBridge(CoreComponent component) {
        this.component = component;
    }

    @Override
    protected void configure() {
        bind(BlockBatchStore.class).toProvider(component::blockBatchStore);
        bind(BlueprintSessions.class).toProvider(component::blueprintSessions);
        bind(CameraMarkers.class).toProvider(component::cameraMarkers);
        bind(CarePackageItem.class).toProvider(component::carePackageItem);
        bind(ConstructionChecks.class).toProvider(component::constructionChecks);
        bind(ConstructionService.class).toProvider(component::constructionService);
        bind(ConstructionSites.class).toProvider(component::constructionSites);
        bind(ConversationManager.class).toProvider(component::conversationManager);
        bind(ConversationRegistry.class).toProvider(component::conversationRegistry);
        bind(CrewRule.class).toProvider(component::crewRule);
        bind(CrewService.class).toProvider(component::crewService);
        bind(CrewTallies.class).toProvider(component::crewTallies);
        bind(CutsceneManager.class).toProvider(component::cutsceneManager);
        bind(CutsceneRegistry.class).toProvider(component::cutsceneRegistry);
        bind(CutsceneViewStore.class).toProvider(component::cutsceneViewStore);
        bind(Excursions.class).toProvider(component::excursions);
        bind(FitCheck.class).toProvider(component::fitCheck);
        bind(GhostPreviews.class).toProvider(component::ghostPreviews);
        bind(IndicatorService.class).toProvider(component::indicatorService);
        bind(LightManager.class).toProvider(component::lightManager);
        bind(LocalSiteRecordImport.class).toProvider(component::localSiteRecordImport);
        bind(LootChestManager.class).toProvider(component::lootChestManager);
        bind(LootSessionController.class).toProvider(component::lootSessionController);
        bind(LootTableRegistry.class).toProvider(component::lootTableRegistry);
        bind(ManifestPublisher.class).toProvider(component::manifestPublisher);
        bind(ModelEngineScriptDispatcher.class).toProvider(component::modelEngineScriptDispatcher);
        bind(MoraleEngine.class).toProvider(component::moraleEngine);
        bind(NetworkPlacement.class).toProvider(component::networkPlacement);
        bind(Payroll.class).toProvider(component::payroll);
        bind(Placement.class).toProvider(component::placement);
        bind(Places.class).toProvider(component::places);
        bind(PlayerWhereabouts.class).toProvider(component::playerWhereabouts);
        bind(Presence.class).toProvider(component::presence);
        bind(ProfessionRegistry.class).toProvider(component::professionRegistry);
        bind(QuestManager.class).toProvider(component::questManager);
        bind(QuestPrimitiveHandlers.class).toProvider(component::questPrimitiveHandlers);
        bind(QuestRegistry.class).toProvider(component::questRegistry);
        bind(Residency.class).toProvider(component::residency);
        bind(RoyalCrateItem.class).toProvider(component::royalCrateItem);
        bind(SceneEffectRegistry.class).toProvider(component::sceneEffectRegistry);
        bind(SceneInteractionRegistry.class).toProvider(component::sceneInteractionRegistry);
        bind(SceneObjectFactoryManager.class).toProvider(component::sceneObjectFactoryManager);
        bind(SceneObjectRegistry.class).toProvider(component::sceneObjectRegistry);
        bind(SchematicRenderer.class).toProvider(component::schematicRenderer);
        bind(SchematicService.class).toProvider(component::schematicService);
        bind(ScopeResolver.class).toProvider(component::scopeResolver);
        bind(ScriptEffects.class).toProvider(component::scriptEffects);
        // Fully qualified, since the site package has a CrewService of its own
        bind(me.mykindos.betterpvp.core.world.settler.crew.CrewService.class).toProvider(component::settlerCrewService);
        bind(SettlerGenerator.class).toProvider(component::settlerGenerator);
        bind(SettlerGrants.class).toProvider(component::settlerGrants);
        bind(SettlerPresence.class).toProvider(component::settlerPresence);
        bind(SettlerService.class).toProvider(component::settlerService);
        bind(SiteInstances.class).toProvider(component::siteInstances);
        bind(SiteLandings.class).toProvider(component::siteLandings);
        bind(SiteOwners.class).toProvider(component::siteOwners);
        bind(SiteRegistry.class).toProvider(component::siteRegistry);
        bind(SiteStorage.class).toProvider(component::siteStorage);
        bind(SiteWorlds.class).toProvider(component::siteWorlds);
        bind(SoundManager.class).toProvider(component::soundManager);
        bind(StructureBlueprintItem.class).toProvider(component::structureBlueprintItem);
        bind(StructureCatalogue.class).toProvider(component::structureCatalogue);
        bind(StructureShapes.class).toProvider(component::structureShapes);
        bind(StructureStatusTracker.class).toProvider(component::structureStatusTracker);
        bind(StructureViews.class).toProvider(component::structureViews);
        bind(TraitRegistry.class).toProvider(component::traitRegistry);
        bind(WorldBlockHandler.class).toProvider(component::worldBlockHandler);
        bind(WorldContentService.class).toProvider(component::worldContentService);
        bind(WorldHandler.class).toProvider(component::worldHandler);
        bind(WorldSites.class).toProvider(component::worldSites);
        bind(ZoneDiscoveryService.class).toProvider(component::zoneDiscoveryService);
        bind(ZoneManager.class).toProvider(component::zoneManager);
        bind(new TypeLiteral<TypedConfig<CutsceneConfig>>() {}).toProvider(component::cutsceneConfig);
        bind(new TypeLiteral<TypedConfig<WorldConfig>>() {}).toProvider(component::worldConfig);
    }

}
