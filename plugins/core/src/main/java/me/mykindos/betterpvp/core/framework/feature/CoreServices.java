package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.block.SmartBlockRegistry;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.chat.network.NetworkChannels;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategoryManager;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.punishments.PunishmentHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.delay.DamageDelayManager;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatLeaderboard;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatStatsRepository;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.cooldowns.persistent.PersistentCooldownService;
import me.mykindos.betterpvp.core.cutscene.CutsceneManager;
import me.mykindos.betterpvp.core.cutscene.CutsceneRegistry;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.framework.agones.ServerDrain;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.source.ActorChainRegistry;
import me.mykindos.betterpvp.core.interaction.source.InteractionDispatcher;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.interaction.state.InteractionStateManager;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemLoader;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.access.RestrictedAccess;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDManager;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;
import me.mykindos.betterpvp.core.item.impl.buildersbox.BuildersBox;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonItem;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerInteraction;
import me.mykindos.betterpvp.core.item.model.override.ItemModelOverrideService;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import me.mykindos.betterpvp.core.item.temper.TemperService;
import me.mykindos.betterpvp.core.light.LightManager;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.loot.chest.LootChestManager;
import me.mykindos.betterpvp.core.loot.session.LootSessionController;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.metal.Runesteel.OreBlock;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.quest.QuestManager;
import me.mykindos.betterpvp.core.quest.ScopeResolver;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.behavior.ModelEngineScriptDispatcher;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffects;
import me.mykindos.betterpvp.core.scene.indicator.IndicatorService;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.stats.LeaderboardSync;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.supplycrate.item.CarePackageItem;
import me.mykindos.betterpvp.core.supplycrate.item.RoyalCrateItem;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.tracking.PlayerActivityService;
import me.mykindos.betterpvp.core.utilities.model.display.PlayerHeadProvider;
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
import me.mykindos.betterpvp.core.world.site.Places;
import me.mykindos.betterpvp.core.world.site.PlayerWhereabouts;
import me.mykindos.betterpvp.core.world.site.SiteLandings;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Residency;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import me.mykindos.betterpvp.core.world.site.SiteWorlds;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;

/**
 * The core services other plugins may use. A plugin's Dagger component depends on this, so anything not listed
 * here is out of reach.
 */
public interface CoreServices {

    AchievementCategoryManager achievementCategoryManager();

    AchievementManager achievementManager();

    ActiveInteractionTracker activeInteractionTracker();

    ActorChainRegistry actorChainRegistry();

    ActorStateStore actorStateStore();

    AgonesLifecycle agonesLifecycle();

    BlockBatchStore blockBatchStore();

    BlockTagManager blockTagManager();

    BlueprintSessions blueprintSessions();

    BuildersBox buildersBox();

    CannonItem cannonItem();

    CannonService cannonService();

    CarePackageItem carePackageItem();

    ClientManager clientManager();

    ClientSQLLayer clientSQLLayer();

    CombatFeaturesService combatFeaturesService();

    CommandManager commandManager();

    ComponentLookupService componentLookupService();

    ComponentSerializationRegistry componentSerializationRegistry();

    ConstructionChecks constructionChecks();

    ConstructionService constructionService();

    ConstructionSites constructionSites();

    ConversationManager conversationManager();

    CooldownManager cooldownManager();

    Core core();

    CraftingRecipeRegistry craftingRecipeRegistry();

    CrewRule crewRule();

    CrewService crewService();

    CrewTallies crewTallies();

    CutsceneManager cutsceneManager();

    CutsceneRegistry cutsceneRegistry();

    DamageDelayManager damageDelayManager();

    DamageEventProcessor damageEventProcessor();

    DamageLogManager damageLogManager();

    Database database();

    EffectManager effectManager();

    EndlessQuiverAbility endlessQuiverAbility();

    EnergyService energyService();

    EntityHealthService entityHealthService();

    Excursions excursions();

    IFilterService filterService();

    FitCheck fitCheck();

    GhostPreviews ghostPreviews();

    GlobalBlockBreakRules globalBlockBreakRules();

    GlobalCombatLeaderboard globalCombatLeaderboard();

    GlobalCombatStatsRepository globalCombatStatsRepository();

    GuiScreens guiScreens();

    ImbuementRecipeRegistry imbuementRecipeRegistry();

    IndicatorService indicatorService();

    InteractionDispatcher interactionDispatcher();

    InteractionExecutor interactionExecutor();

    InteractionStateManager interactionStateManager();

    InviteHandler inviteHandler();

    ItemAccessService itemAccessService();

    ItemFactory itemFactory();

    ItemLoader itemLoader();

    ItemModelOverrideService itemModelOverrideService();

    ItemRegistry itemRegistry();

    LeaderboardManager leaderboardManager();

    LeaderboardSync leaderboardSync();

    Ledger ledger();

    LightManager lightManager();

    LogRepository logRepository();

    LootChestManager lootChestManager();

    LootSessionController lootSessionController();

    LootTableRegistry lootTableRegistry();

    MessageBus messageBus();

    ModelEngineScriptDispatcher modelEngineScriptDispatcher();

    MoraleEngine moraleEngine();

    NatsConnection natsConnection();

    NetworkChannels networkChannels();

    NetworkLayer networkLayer();

    NetworkRoster networkRoster();

    OfflineMessagesHandler offlineMessagesHandler();

    PacketHatController packetHatController();

    Payroll payroll();

    PersistentCooldownService persistentCooldownService();

    Placement placement();

    Places places();

    PlayerActivityService playerActivityService();

    PlayerDataFlushes playerDataFlushes();

    PlayerHeadProvider playerHeadProvider();

    PlayerWhereabouts playerWhereabouts();

    ProfessionRegistry professionRegistry();

    PropertyMapper propertyMapper();

    PunishmentHandler punishmentHandler();

    PurityReforgeBiasRegistry purityReforgeBiasRegistry();

    QuestManager questManager();

    QuestPrimitiveHandlers questPrimitiveHandlers();

    RealmManager realmManager();

    RecipeRegistries recipeRegistries();

    Residency residency();

    RestrictedAccess restrictedAccess();

    RoleGate roleGate();

    RoyalCrateItem royalCrateItem();

    RuneSlotDistributionRegistry runeSlotDistributionRegistry();

    OreBlock runesteelOreBlock();

    SceneInteractionRegistry sceneInteractionRegistry();

    SceneObjectFactoryManager sceneObjectFactoryManager();

    SceneObjectRegistry sceneObjectRegistry();

    SchematicRenderer schematicRenderer();

    SchematicService schematicService();

    ScopeResolver scopeResolver();

    ScriptEffects scriptEffects();

    // Fully qualified, since the site package has a CrewService of its own
    me.mykindos.betterpvp.core.world.settler.crew.CrewService settlerCrewService();

    ServerDrain serverDrain();

    SettlerGenerator settlerGenerator();

    SettlerGrants settlerGrants();

    SettlerPresence settlerPresence();

    SettlerService settlerService();

    SidebarController sidebarController();

    SiteInstances siteInstances();

    SiteLandings siteLandings();

    SiteOwners siteOwners();

    SiteRegistry siteRegistry();

    SiteStorage siteStorage();

    SiteWorlds siteWorlds();

    SmartBlockFactory smartBlockFactory();

    SmartBlockRegistry smartBlockRegistry();

    SocketableRegistry socketableRegistry();

    SoundManager soundManager();

    StructureCatalogue structureCatalogue();

    StructureShapes structureShapes();

    StructureStatusTracker structureStatusTracker();

    StructureViews structureViews();

    TaskScheduler taskScheduler();

    TeleportRules teleportRules();

    TemperService temperService();

    ThrowableHandler throwableHandler();

    TipManager tipManager();

    TraitRegistry traitRegistry();

    TreeFellerInteraction treeFellerInteraction();

    UpdateEventExecutor updateEventExecutor();

    UUIDManager uuidManager();

    WorldBlockHandler worldBlockHandler();

    WorldContentService worldContentService();

    WorldHandler worldHandler();

    WorldSites worldSites();

    ZoneManager zoneManager();

}
