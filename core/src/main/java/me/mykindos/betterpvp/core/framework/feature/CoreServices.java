package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.delay.DamageDelayManager;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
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
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerInteraction;
import me.mykindos.betterpvp.core.item.model.override.ItemModelOverrideService;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import me.mykindos.betterpvp.core.item.temper.TemperService;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.loot.session.LootSessionController;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.quest.QuestManager;
import me.mykindos.betterpvp.core.quest.ScopeResolver;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.indicator.IndicatorService;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.utilities.model.display.PlayerHeadProvider;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSites;
import me.mykindos.betterpvp.core.world.schematic.BlockBatchStore;
import me.mykindos.betterpvp.core.world.schematic.SchematicRenderer;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Residency;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import me.mykindos.betterpvp.core.world.site.SiteWorlds;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;

/**
 * The core services other plugins may use. A plugin's Dagger component depends on this, so anything not listed
 * here is out of reach.
 */
public interface CoreServices {

    AchievementManager achievementManager();

    BlockBatchStore blockBatchStore();

    BlockTagManager blockTagManager();

    CannonService cannonService();

    ClientManager clientManager();

    CombatFeaturesService combatFeaturesService();

    CommandManager commandManager();

    ComponentLookupService componentLookupService();

    ConversationManager conversationManager();

    CooldownManager cooldownManager();

    Core core();

    CraftingRecipeRegistry craftingRecipeRegistry();

    CrewService crewService();

    CutsceneManager cutsceneManager();

    CutsceneRegistry cutsceneRegistry();

    DamageDelayManager damageDelayManager();

    DamageLogManager damageLogManager();

    Database database();

    EffectManager effectManager();

    EndlessQuiverAbility endlessQuiverAbility();

    EnergyService energyService();

    EntityHealthService entityHealthService();

    GlobalBlockBreakRules globalBlockBreakRules();

    GlobalCombatLeaderboard globalCombatLeaderboard();

    GlobalCombatStatsRepository globalCombatStatsRepository();

    GuiScreens guiScreens();

    IndicatorService indicatorService();

    ItemAccessService itemAccessService();

    ItemFactory itemFactory();

    ItemModelOverrideService itemModelOverrideService();

    ItemRegistry itemRegistry();

    LeaderboardManager leaderboardManager();

    Ledger ledger();

    LootSessionController lootSessionController();

    LootTableRegistry lootTableRegistry();

    PersistentCooldownService persistentCooldownService();

    Placement placement();

    PlayerDataFlushes playerDataFlushes();

    PlayerHeadProvider playerHeadProvider();

    PropertyMapper propertyMapper();

    PurityReforgeBiasRegistry purityReforgeBiasRegistry();

    QuestManager questManager();

    QuestPrimitiveHandlers questPrimitiveHandlers();

    RecipeRegistries recipeRegistries();

    Residency residency();

    RuneSlotDistributionRegistry runeSlotDistributionRegistry();

    SceneInteractionRegistry sceneInteractionRegistry();

    SceneObjectFactoryManager sceneObjectFactoryManager();

    SceneObjectRegistry sceneObjectRegistry();

    SchematicRenderer schematicRenderer();

    SchematicService schematicService();

    ScopeResolver scopeResolver();

    SidebarController sidebarController();

    SiteInstances siteInstances();

    SiteOwners siteOwners();

    SiteRegistry siteRegistry();

    SiteWorlds siteWorlds();

    TaskScheduler taskScheduler();

    TemperService temperService();

    ThrowableHandler throwableHandler();

    TipManager tipManager();

    TreeFellerInteraction treeFellerInteraction();

    UpdateEventExecutor updateEventExecutor();

    WorldBlockHandler worldBlockHandler();

    WorldContentService worldContentService();

    WorldSites worldSites();

    ZoneManager zoneManager();

}
