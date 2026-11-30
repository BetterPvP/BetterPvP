package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.AbstractModule;
import com.google.inject.TypeLiteral;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.delay.DamageDelayManager;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.CommandsConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cutscene.CutsceneConfig;
import me.mykindos.betterpvp.core.cutscene.CutsceneRegistry;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.ProtectionConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.framework.agones.AgonesConfig;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRulesImpl;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.economy.CoinDropConfig;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.metrics.MetricsConfig;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.framework.updater.UpdaterConfig;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerConfig;
import me.mykindos.betterpvp.core.item.model.override.ItemModelOverrideService;
import me.mykindos.betterpvp.core.item.overload.OverloadConfig;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import me.mykindos.betterpvp.core.loot.session.LootSessionController;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.quest.ScopeResolver;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.repair.RepairConfig;
import me.mykindos.betterpvp.core.repair.SalvageConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.indicator.IndicatorService;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;
import me.mykindos.betterpvp.core.trade.TradeConfig;
import me.mykindos.betterpvp.core.utilities.model.display.PlayerHeadProvider;
import me.mykindos.betterpvp.core.world.WorldConfig;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.FitCheck;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureShapes;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.view.StructureViews;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSites;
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
import me.mykindos.betterpvp.core.world.site.Places;
import me.mykindos.betterpvp.core.world.site.PlayerWhereabouts;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteLandings;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import me.mykindos.betterpvp.core.world.site.SiteWorlds;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;

/**
 * Puts the services {@link CoreComponent} builds into Guice, so a class Guice still builds gets core's one instance
 * of each instead of making its own.
 * <p>
 * Each binding asks the component when Guice first needs it, because a Dagger-built service may depend on one Guice
 * builds, and Guice's injector does not exist yet while this module is installed.
 */
public final class CoreBridgeModule extends AbstractModule {

    private final CoreComponent component;

    public CoreBridgeModule(CoreComponent component) {
        this.component = component;
    }

    @Override
    protected void configure() {
        bind(new TypeLiteral<TypedConfig<ActivityConfig>>() {}).toProvider(component::activityConfig);
        bind(new TypeLiteral<TypedConfig<AgonesConfig>>() {}).toProvider(component::agonesConfig);
        bind(new TypeLiteral<TypedConfig<ClientConfig>>() {}).toProvider(component::clientConfig);
        bind(new TypeLiteral<TypedConfig<CoinDropConfig>>() {}).toProvider(component::coinDropConfig);
        bind(new TypeLiteral<TypedConfig<CombatConfig>>() {}).toProvider(component::combatConfig);
        bind(new TypeLiteral<TypedConfig<CommandsConfig>>() {}).toProvider(component::commandsConfig);
        bind(new TypeLiteral<TypedConfig<CutsceneConfig>>() {}).toProvider(component::cutsceneConfig);
        bind(new TypeLiteral<TypedConfig<DiscordConfig>>() {}).toProvider(component::discordConfig);
        bind(new TypeLiteral<TypedConfig<EnergyConfig>>() {}).toProvider(component::energyConfig);
        bind(new TypeLiteral<TypedConfig<MetricsConfig>>() {}).toProvider(component::metricsConfig);
        bind(new TypeLiteral<TypedConfig<OverloadConfig>>() {}).toProvider(component::overloadConfig);
        bind(new TypeLiteral<TypedConfig<ProtectionConfig>>() {}).toProvider(component::protectionConfig);
        bind(new TypeLiteral<TypedConfig<RepairConfig>>() {}).toProvider(component::repairConfig);
        bind(new TypeLiteral<TypedConfig<ResourcePackConfig>>() {}).toProvider(component::resourcePackConfig);
        bind(new TypeLiteral<TypedConfig<SalvageConfig>>() {}).toProvider(component::salvageConfig);
        bind(new TypeLiteral<TypedConfig<TipConfig>>() {}).toProvider(component::tipConfig);
        bind(new TypeLiteral<TypedConfig<TradeConfig>>() {}).toProvider(component::tradeConfig);
        bind(new TypeLiteral<TypedConfig<TreeFellerConfig>>() {}).toProvider(component::treeFellerConfig);
        bind(new TypeLiteral<TypedConfig<UpdaterConfig>>() {}).toProvider(component::updaterConfig);
        bind(new TypeLiteral<TypedConfig<WorldConfig>>() {}).toProvider(component::worldConfig);
        bind(BlockBatchStore.class).toProvider(component::blockBatchStore);
        bind(BlockTagManager.class).toProvider(component::blockTagManager);
        bind(CombatFeaturesService.class).toProvider(component::combatFeaturesService);
        bind(CommandManager.class).toProvider(component::commandManager);
        bind(ComponentLookupService.class).toProvider(component::componentLookupService);
        bind(ComponentSerializationRegistry.class).toProvider(component::componentSerializationRegistry);
        bind(ConstructionChecks.class).toProvider(component::constructionChecks);
        bind(ConstructionService.class).toProvider(component::constructionService);
        bind(ConstructionSites.class).toProvider(component::constructionSites);
        bind(CrewRule.class).toProvider(component::crewRule);
        bind(CrewService.class).toProvider(component::crewService);
        bind(CrewTallies.class).toProvider(component::crewTallies);
        bind(CutsceneRegistry.class).toProvider(component::cutsceneRegistry);
        bind(DamageDelayManager.class).toProvider(component::damageDelayManager);
        bind(DamageLogManager.class).toProvider(component::damageLogManager);
        bind(Database.class).toProvider(component::database);
        bind(EffectManager.class).toProvider(component::effectManager);
        bind(EntityHealthService.class).toProvider(component::entityHealthService);
        bind(FitCheck.class).toProvider(component::fitCheck);
        bind(GhostPreviews.class).toProvider(component::ghostPreviews);
        bind(GlobalBlockBreakRules.class).toProvider(component::globalBlockBreakRules);
        bind(GlobalBlockBreakRulesImpl.class).toProvider(component::globalBlockBreakRulesImpl);
        bind(IndicatorService.class).toProvider(component::indicatorService);
        bind(ItemAccessService.class).toProvider(component::itemAccessService);
        bind(ItemFactory.class).toProvider(component::itemFactory);
        bind(ItemModelOverrideService.class).toProvider(component::itemModelOverrideService);
        bind(ItemRegistry.class).toProvider(component::itemRegistry);
        bind(LeaderboardManager.class).toProvider(component::leaderboardManager);
        bind(Ledger.class).toProvider(component::ledger);
        bind(LootSessionController.class).toProvider(component::lootSessionController);
        bind(MoraleEngine.class).toProvider(component::moraleEngine);
        bind(NatsConnection.class).toProvider(component::natsConnection);
        bind(Payroll.class).toProvider(component::payroll);
        bind(Places.class).toProvider(component::places);
        bind(PlayerDataFlushes.class).toProvider(component::playerDataFlushes);
        bind(PlayerHeadProvider.class).toProvider(component::playerHeadProvider);
        bind(PlayerWhereabouts.class).toProvider(component::playerWhereabouts);
        bind(ProfessionRegistry.class).toProvider(component::professionRegistry);
        bind(PropertyMapper.class).toProvider(component::propertyMapper);
        bind(QuestPrimitiveHandlers.class).toProvider(component::questPrimitiveHandlers);
        bind(RecipeRegistries.class).toProvider(component::recipeRegistries);
        bind(RoleGate.class).toProvider(component::roleGate);
        bind(SceneInteractionRegistry.class).toProvider(component::sceneInteractionRegistry);
        bind(SceneObjectFactoryManager.class).toProvider(component::sceneObjectFactoryManager);
        bind(SceneObjectRegistry.class).toProvider(component::sceneObjectRegistry);
        bind(SchematicRenderer.class).toProvider(component::schematicRenderer);
        bind(SchematicService.class).toProvider(component::schematicService);
        bind(ScopeResolver.class).toProvider(component::scopeResolver);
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
        bind(StructureCatalogue.class).toProvider(component::structureCatalogue);
        bind(StructureShapes.class).toProvider(component::structureShapes);
        bind(StructureStatusTracker.class).toProvider(component::structureStatusTracker);
        bind(StructureViews.class).toProvider(component::structureViews);
        bind(TaskScheduler.class).toProvider(component::taskScheduler);
        bind(ThrowableHandler.class).toProvider(component::throwableHandler);
        bind(TipManager.class).toProvider(component::tipManager);
        bind(TraitRegistry.class).toProvider(component::traitRegistry);
        bind(UpdateEventExecutor.class).toProvider(component::updateEventExecutor);
        bind(WorldBlockHandler.class).toProvider(component::worldBlockHandler);
        bind(WorldContentService.class).toProvider(component::worldContentService);
        bind(WorldSites.class).toProvider(component::worldSites);
        bind(ZoneManager.class).toProvider(component::zoneManager);
    }

}
