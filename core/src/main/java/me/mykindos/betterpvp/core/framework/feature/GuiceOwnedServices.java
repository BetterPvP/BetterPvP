package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.chat.network.NetworkChannels;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatLeaderboard;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatStatsRepository;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.cooldowns.persistent.PersistentCooldownService;
import me.mykindos.betterpvp.core.cutscene.CutsceneManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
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
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Residency;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    AchievementManager achievementManager();

    AgonesLifecycle agonesLifecycle();

    BlueprintSessions blueprintSessions();

    CannonService cannonService();

    ConversationManager conversationManager();

    CooldownManager cooldownManager();

    CraftingRecipeRegistry craftingRecipeRegistry();

    CutsceneManager cutsceneManager();

    EndlessQuiverAbility endlessQuiverAbility();

    EnergyService energyService();

    GlobalCombatLeaderboard globalCombatLeaderboard();

    GlobalCombatStatsRepository globalCombatStatsRepository();

    GuiScreens guiScreens();

    InviteHandler inviteHandler();

    LogRepository logRepository();

    LootTableRegistry lootTableRegistry();

    NetworkChannels networkChannels();

    NetworkRoster networkRoster();

    OfflineMessagesHandler offlineMessagesHandler();

    PacketHatController packetHatController();

    PersistentCooldownService persistentCooldownService();

    Placement placement();

    PurityReforgeBiasRegistry purityReforgeBiasRegistry();

    QuestManager questManager();

    Residency residency();

    RuneSlotDistributionRegistry runeSlotDistributionRegistry();

    SidebarController sidebarController();

    SocketableRegistry socketableRegistry();

    StatSerializationRegistry statSerializationRegistry();

    TemperService temperService();

    TreeFellerInteraction treeFellerInteraction();

}
