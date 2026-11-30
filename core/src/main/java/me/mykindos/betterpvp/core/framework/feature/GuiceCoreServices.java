package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Injector;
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
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.quest.QuestManager;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.construction.view.StructureViews;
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
import me.mykindos.betterpvp.core.world.site.SiteWorlds;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;

import java.util.function.Supplier;

/**
 * {@link GuiceOwnedServices} answered from core's Guice injector. Core builds this before the injector exists, so
 * each service is looked up when it is first asked for.
 */
public final class GuiceCoreServices implements GuiceOwnedServices {

    private final Supplier<Injector> injector;

    public GuiceCoreServices(Supplier<Injector> injector) {
        this.injector = injector;
    }

    @Override
    public AchievementManager achievementManager() {
        return guice().getInstance(AchievementManager.class);
    }

    @Override
    public AgonesLifecycle agonesLifecycle() {
        return guice().getInstance(AgonesLifecycle.class);
    }

    @Override
    public BlockTagManager blockTagManager() {
        return guice().getInstance(BlockTagManager.class);
    }

    @Override
    public BlueprintSessions blueprintSessions() {
        return guice().getInstance(BlueprintSessions.class);
    }

    @Override
    public CannonService cannonService() {
        return guice().getInstance(CannonService.class);
    }

    @Override
    public ClientManager clientManager() {
        return guice().getInstance(ClientManager.class);
    }

    @Override
    public ComponentLookupService componentLookupService() {
        return guice().getInstance(ComponentLookupService.class);
    }

    @Override
    public ConstructionChecks constructionChecks() {
        return guice().getInstance(ConstructionChecks.class);
    }

    @Override
    public ConstructionService constructionService() {
        return guice().getInstance(ConstructionService.class);
    }

    @Override
    public ConstructionSites constructionSites() {
        return guice().getInstance(ConstructionSites.class);
    }

    @Override
    public ConversationManager conversationManager() {
        return guice().getInstance(ConversationManager.class);
    }

    @Override
    public CooldownManager cooldownManager() {
        return guice().getInstance(CooldownManager.class);
    }

    @Override
    public CraftingRecipeRegistry craftingRecipeRegistry() {
        return guice().getInstance(CraftingRecipeRegistry.class);
    }

    @Override
    public CrewRule crewRule() {
        return guice().getInstance(CrewRule.class);
    }

    @Override
    public CrewService crewService() {
        return guice().getInstance(CrewService.class);
    }

    @Override
    public CrewTallies crewTallies() {
        return guice().getInstance(CrewTallies.class);
    }

    @Override
    public CutsceneManager cutsceneManager() {
        return guice().getInstance(CutsceneManager.class);
    }

    @Override
    public Database database() {
        return guice().getInstance(Database.class);
    }

    @Override
    public EndlessQuiverAbility endlessQuiverAbility() {
        return guice().getInstance(EndlessQuiverAbility.class);
    }

    @Override
    public EnergyService energyService() {
        return guice().getInstance(EnergyService.class);
    }

    @Override
    public EntityHealthService entityHealthService() {
        return guice().getInstance(EntityHealthService.class);
    }

    @Override
    public GlobalBlockBreakRules globalBlockBreakRules() {
        return guice().getInstance(GlobalBlockBreakRules.class);
    }

    @Override
    public GlobalCombatLeaderboard globalCombatLeaderboard() {
        return guice().getInstance(GlobalCombatLeaderboard.class);
    }

    @Override
    public GlobalCombatStatsRepository globalCombatStatsRepository() {
        return guice().getInstance(GlobalCombatStatsRepository.class);
    }

    @Override
    public GuiScreens guiScreens() {
        return guice().getInstance(GuiScreens.class);
    }

    @Override
    public ItemFactory itemFactory() {
        return guice().getInstance(ItemFactory.class);
    }

    @Override
    public ItemModelOverrideService itemModelOverrideService() {
        return guice().getInstance(ItemModelOverrideService.class);
    }

    @Override
    public Ledger ledger() {
        return guice().getInstance(Ledger.class);
    }

    @Override
    public LootTableRegistry lootTableRegistry() {
        return guice().getInstance(LootTableRegistry.class);
    }

    @Override
    public MoraleEngine moraleEngine() {
        return guice().getInstance(MoraleEngine.class);
    }

    @Override
    public PacketHatController packetHatController() {
        return guice().getInstance(PacketHatController.class);
    }

    @Override
    public Payroll payroll() {
        return guice().getInstance(Payroll.class);
    }

    @Override
    public PersistentCooldownService persistentCooldownService() {
        return guice().getInstance(PersistentCooldownService.class);
    }

    @Override
    public Placement placement() {
        return guice().getInstance(Placement.class);
    }

    @Override
    public Places places() {
        return guice().getInstance(Places.class);
    }

    @Override
    public PlayerWhereabouts playerWhereabouts() {
        return guice().getInstance(PlayerWhereabouts.class);
    }

    @Override
    public PropertyMapper propertyMapper() {
        return guice().getInstance(PropertyMapper.class);
    }

    @Override
    public PurityReforgeBiasRegistry purityReforgeBiasRegistry() {
        return guice().getInstance(PurityReforgeBiasRegistry.class);
    }

    @Override
    public QuestManager questManager() {
        return guice().getInstance(QuestManager.class);
    }

    @Override
    public Residency residency() {
        return guice().getInstance(Residency.class);
    }

    @Override
    public RoleGate roleGate() {
        return guice().getInstance(RoleGate.class);
    }

    @Override
    public RuneSlotDistributionRegistry runeSlotDistributionRegistry() {
        return guice().getInstance(RuneSlotDistributionRegistry.class);
    }

    @Override
    public me.mykindos.betterpvp.core.world.settler.crew.CrewService settlerCrewService() {
        return guice().getInstance(me.mykindos.betterpvp.core.world.settler.crew.CrewService.class);
    }

    @Override
    public SettlerGrants settlerGrants() {
        return guice().getInstance(SettlerGrants.class);
    }

    @Override
    public SettlerPresence settlerPresence() {
        return guice().getInstance(SettlerPresence.class);
    }

    @Override
    public SidebarController sidebarController() {
        return guice().getInstance(SidebarController.class);
    }

    @Override
    public SiteInstances siteInstances() {
        return guice().getInstance(SiteInstances.class);
    }

    @Override
    public SiteStorage siteStorage() {
        return guice().getInstance(SiteStorage.class);
    }

    @Override
    public SiteWorlds siteWorlds() {
        return guice().getInstance(SiteWorlds.class);
    }

    @Override
    public StructureViews structureViews() {
        return guice().getInstance(StructureViews.class);
    }

    @Override
    public TemperService temperService() {
        return guice().getInstance(TemperService.class);
    }

    @Override
    public TreeFellerInteraction treeFellerInteraction() {
        return guice().getInstance(TreeFellerInteraction.class);
    }

    private Injector guice() {
        final Injector guice = injector.get();
        if (guice == null) {
            throw new IllegalStateException("A Guice-built core service was asked for before core's injector exists");
        }
        return guice;
    }

}
