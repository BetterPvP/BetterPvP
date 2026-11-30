package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatLeaderboard;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatStatsRepository;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.cooldowns.persistent.PersistentCooldownService;
import me.mykindos.betterpvp.core.cutscene.CutsceneManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import me.mykindos.betterpvp.core.item.ItemFactory;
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
import me.mykindos.betterpvp.core.quest.QuestManager;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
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
import me.mykindos.betterpvp.core.world.schematic.SchematicRenderer;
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
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Places;
import me.mykindos.betterpvp.core.world.site.PlayerWhereabouts;
import me.mykindos.betterpvp.core.world.site.Residency;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteLandings;
import me.mykindos.betterpvp.core.world.site.SiteWorlds;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    AchievementManager achievementManager();

    AgonesLifecycle agonesLifecycle();

    BlockTagManager blockTagManager();

    BlueprintSessions blueprintSessions();

    CannonService cannonService();

    ClientManager clientManager();

    ComponentLookupService componentLookupService();

    ConstructionChecks constructionChecks();

    ConstructionService constructionService();

    ConstructionSites constructionSites();

    ConversationManager conversationManager();

    CooldownManager cooldownManager();

    CraftingRecipeRegistry craftingRecipeRegistry();

    CrewRule crewRule();

    CrewService crewService();

    CrewTallies crewTallies();

    CutsceneManager cutsceneManager();

    Database database();

    EndlessQuiverAbility endlessQuiverAbility();

    EnergyService energyService();

    EntityHealthService entityHealthService();

    FitCheck fitCheck();

    GhostPreviews ghostPreviews();

    GlobalBlockBreakRules globalBlockBreakRules();

    GlobalCombatLeaderboard globalCombatLeaderboard();

    GlobalCombatStatsRepository globalCombatStatsRepository();

    GuiScreens guiScreens();

    ItemFactory itemFactory();

    ItemModelOverrideService itemModelOverrideService();

    Ledger ledger();

    LootSessionController lootSessionController();

    LootTableRegistry lootTableRegistry();

    MoraleEngine moraleEngine();

    PacketHatController packetHatController();

    Payroll payroll();

    PersistentCooldownService persistentCooldownService();

    Placement placement();

    Places places();

    PlayerWhereabouts playerWhereabouts();

    ProfessionRegistry professionRegistry();

    PropertyMapper propertyMapper();

    PurityReforgeBiasRegistry purityReforgeBiasRegistry();

    QuestManager questManager();

    Residency residency();

    RoleGate roleGate();

    RuneSlotDistributionRegistry runeSlotDistributionRegistry();

    SchematicRenderer schematicRenderer();

    // Fully qualified, since the site package has a CrewService of its own
    me.mykindos.betterpvp.core.world.settler.crew.CrewService settlerCrewService();

    SettlerGenerator settlerGenerator();

    SettlerGrants settlerGrants();

    SettlerPresence settlerPresence();

    SettlerService settlerService();

    SidebarController sidebarController();

    SiteInstances siteInstances();

    SiteLandings siteLandings();

    SiteStorage siteStorage();

    SiteWorlds siteWorlds();

    StructureCatalogue structureCatalogue();

    StructureShapes structureShapes();

    StructureStatusTracker structureStatusTracker();

    StructureViews structureViews();

    TemperService temperService();

    TraitRegistry traitRegistry();

    TreeFellerInteraction treeFellerInteraction();

    WorldBlockHandler worldBlockHandler();

    WorldContentService worldContentService();

    WorldSites worldSites();

}
