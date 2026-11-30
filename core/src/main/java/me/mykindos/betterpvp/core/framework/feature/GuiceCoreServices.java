package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Injector;
import java.util.function.Supplier;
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
    public BlueprintSessions blueprintSessions() {
        return guice().getInstance(BlueprintSessions.class);
    }

    @Override
    public CannonService cannonService() {
        return guice().getInstance(CannonService.class);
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
    public CutsceneManager cutsceneManager() {
        return guice().getInstance(CutsceneManager.class);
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
    public InviteHandler inviteHandler() {
        return guice().getInstance(InviteHandler.class);
    }

    @Override
    public LogRepository logRepository() {
        return guice().getInstance(LogRepository.class);
    }

    @Override
    public LootTableRegistry lootTableRegistry() {
        return guice().getInstance(LootTableRegistry.class);
    }

    @Override
    public NetworkChannels networkChannels() {
        return guice().getInstance(NetworkChannels.class);
    }

    @Override
    public NetworkRoster networkRoster() {
        return guice().getInstance(NetworkRoster.class);
    }

    @Override
    public OfflineMessagesHandler offlineMessagesHandler() {
        return guice().getInstance(OfflineMessagesHandler.class);
    }

    @Override
    public PacketHatController packetHatController() {
        return guice().getInstance(PacketHatController.class);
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
    public RuneSlotDistributionRegistry runeSlotDistributionRegistry() {
        return guice().getInstance(RuneSlotDistributionRegistry.class);
    }

    @Override
    public SidebarController sidebarController() {
        return guice().getInstance(SidebarController.class);
    }

    @Override
    public SocketableRegistry socketableRegistry() {
        return guice().getInstance(SocketableRegistry.class);
    }

    @Override
    public StatSerializationRegistry statSerializationRegistry() {
        return guice().getInstance(StatSerializationRegistry.class);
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
