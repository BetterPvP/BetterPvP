package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatLeaderboard;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatStatsRepository;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.cooldowns.persistent.PersistentCooldownService;
import me.mykindos.betterpvp.core.cutscene.CutsceneManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.component.impl.stat.serialization.StatSerializationRegistry;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerInteraction;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.item.temper.TemperService;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.quest.QuestManager;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.construction.view.StructureViews;
import me.mykindos.betterpvp.core.world.settler.crew.CrewTallies;
import me.mykindos.betterpvp.core.world.settler.morale.MoraleEngine;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerPresence;
import me.mykindos.betterpvp.core.world.settler.wage.Payroll;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Places;
import me.mykindos.betterpvp.core.world.site.PlayerWhereabouts;
import me.mykindos.betterpvp.core.world.site.Residency;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteWorlds;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    AchievementManager achievementManager();

    AgonesLifecycle agonesLifecycle();

    BlueprintSessions blueprintSessions();

    CannonService cannonService();

    ClientManager clientManager();

    ConstructionChecks constructionChecks();

    ConstructionService constructionService();

    ConstructionSites constructionSites();

    ConversationManager conversationManager();

    CooldownManager cooldownManager();

    CraftingRecipeRegistry craftingRecipeRegistry();

    CrewService crewService();

    CrewTallies crewTallies();

    CutsceneManager cutsceneManager();

    EndlessQuiverAbility endlessQuiverAbility();

    EnergyService energyService();

    GlobalCombatLeaderboard globalCombatLeaderboard();

    GlobalCombatStatsRepository globalCombatStatsRepository();

    GuiScreens guiScreens();

    Ledger ledger();

    LogRepository logRepository();

    LootTableRegistry lootTableRegistry();

    MessageBus messageBus();

    MoraleEngine moraleEngine();

    NatsConnection natsConnection();

    NetworkRoster networkRoster();

    PacketHatController packetHatController();

    Payroll payroll();

    PersistentCooldownService persistentCooldownService();

    Placement placement();

    Places places();

    PlayerWhereabouts playerWhereabouts();

    PurityReforgeBiasRegistry purityReforgeBiasRegistry();

    QuestManager questManager();

    Residency residency();

    RoleGate roleGate();

    RuneSlotDistributionRegistry runeSlotDistributionRegistry();

    // Fully qualified, since the site package has a CrewService of its own
    me.mykindos.betterpvp.core.world.settler.crew.CrewService settlerCrewService();

    SettlerPresence settlerPresence();

    SidebarController sidebarController();

    SiteInstances siteInstances();

    SiteWorlds siteWorlds();

    SocketableRegistry socketableRegistry();

    StatSerializationRegistry statSerializationRegistry();

    StructureViews structureViews();

    TemperService temperService();

    TreeFellerInteraction treeFellerInteraction();

}
