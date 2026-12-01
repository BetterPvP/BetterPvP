package me.mykindos.betterpvp.core.framework.feature;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import java.util.Map;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.chat.ignore.IIgnoreService;
import me.mykindos.betterpvp.core.chat.network.PrivateMessages;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategoryManager;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.client.punishments.PunishmentRepository;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer;
import me.mykindos.betterpvp.core.client.stats.StatBuilder;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.command.CommandsConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cutscene.CutsceneConfig;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.skip.CutsceneViewStore;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.effects.ProtectionConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.framework.agones.AgonesConfig;
import me.mykindos.betterpvp.core.framework.agones.GameServerSdk;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRulesImpl;
import me.mykindos.betterpvp.core.framework.economy.CoinDropConfig;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerModule;
import me.mykindos.betterpvp.core.framework.hat.HatProtocol;
import me.mykindos.betterpvp.core.framework.metrics.MetricsConfig;
import me.mykindos.betterpvp.core.framework.net.NetModule;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.framework.updater.UpdaterConfig;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeBootstrap;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketablesModule;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypeRegistry;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.impl.Blackroot;
import me.mykindos.betterpvp.core.item.impl.CharcoalItem;
import me.mykindos.betterpvp.core.item.impl.Cloth;
import me.mykindos.betterpvp.core.item.impl.CutStone;
import me.mykindos.betterpvp.core.item.impl.EternalFlame;
import me.mykindos.betterpvp.core.item.impl.ItemsModule;
import me.mykindos.betterpvp.core.item.impl.RunicDust;
import me.mykindos.betterpvp.core.item.impl.RunicPlate;
import me.mykindos.betterpvp.core.item.impl.ShadowQuill;
import me.mykindos.betterpvp.core.item.impl.buildersbox.BuildersBox;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonItem;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonAmmoModule;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonAmmoRegistry;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonConfig;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonFactory;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonStore;
import me.mykindos.betterpvp.core.item.impl.cannon.ride.CannonRideService;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerConfig;
import me.mykindos.betterpvp.core.item.overload.OverloadConfig;
import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import me.mykindos.betterpvp.core.playerstate.NetworkRosterModule;
import me.mykindos.betterpvp.core.quest.QuestRegistry;
import me.mykindos.betterpvp.core.quest.conversation.ConversationRegistry;
import me.mykindos.betterpvp.core.recipe.minecraft.MinecraftCraftingRecipeAdapter;
import me.mykindos.betterpvp.core.repair.RepairConfig;
import me.mykindos.betterpvp.core.repair.SalvageConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;
import me.mykindos.betterpvp.core.trade.TradeConfig;
import me.mykindos.betterpvp.core.world.WorldConfig;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.construction.blueprint.StructureBlueprintItem;
import me.mykindos.betterpvp.core.world.site.NetworkPlacement;
import me.mykindos.betterpvp.core.world.site.PlacementModule;

/**
 * Core's Dagger component, and the {@link CoreServices} that plugins depend on. It builds its services itself, apart
 * from those {@link GuiceOwnedServices} supplies.
 */
@Singleton
@Component(dependencies = GuiceOwnedServices.class, modules = {
        CannonAmmoModule.class, CoreBindingsModule.class, CoreConfigModule.class, CoreFeaturesModule.class,
        ItemsModule.class, LedgerModule.class, NetModule.class, NetworkRosterModule.class, PlacementModule.class,
        SocketablesModule.class})
public interface CoreComponent extends CoreServices {

    /** Core's own features, which {@code Core} enables before its classpath scans. */
    Map<Class<?>, Provider<Feature>> features();

    // Only classes Guice still builds ask for these, through the bridge, so they stay out of CoreServices
    AchievementCategoryManager achievementCategoryManager();

    Blackroot blackroot();

    BuildersBox buildersBox();

    CameraMarkers cameraMarkers();

    CannonAmmoRegistry cannonAmmoRegistry();

    CannonConfig cannonConfig();

    CannonFactory cannonFactory();

    CannonItem cannonItem();

    CannonRideService cannonRideService();

    CannonStore cannonStore();

    CharcoalItem charcoalItem();

    ClientSQLLayer clientSQLLayer();

    Cloth cloth();

    ComponentSerializationRegistry componentSerializationRegistry();

    ConversationRegistry conversationRegistry();

    CutsceneViewStore cutsceneViewStore();

    CutStone cutStone();

    DialogSessions dialogSessions();

    EternalFlame eternalFlame();

    GameServerSdk gameServerSdk();

    GlobalBlockBreakRulesImpl globalBlockBreakRulesImpl();

    HatProtocol hatProtocol();

    IIgnoreService iIgnoreService();

    ImbuementRecipeBootstrap imbuementRecipeBootstrap();

    MinecraftCraftingRecipeAdapter minecraftCraftingRecipeAdapter();

    NetworkLayer networkLayer();

    NetworkPlacement networkPlacement();

    PlayerChanges playerChanges();

    PlayerTransfer playerTransfer();

    PrivateMessages privateMessages();

    PunishmentRepository punishmentRepository();

    QuestRegistry questRegistry();

    RuleManager ruleManager();

    RunicDust runicDust();

    RunicPlate runicPlate();

    ServerLabel serverLabel();

    ShadowQuill shadowQuill();

    SiteDirectory siteDirectory();

    SiteHosts siteHosts();

    SocketableRegistry socketableRegistry();

    StatBuilder statBuilder();

    StatTypeRegistry statTypeRegistry();

    StructureBlueprintItem structureBlueprintItem();

    WorldHandler worldHandler();

    TypedConfig<ActivityConfig> activityConfig();

    TypedConfig<AgonesConfig> agonesConfig();

    TypedConfig<ClientConfig> clientConfig();

    TypedConfig<CoinDropConfig> coinDropConfig();

    TypedConfig<CombatConfig> combatConfig();

    TypedConfig<CommandsConfig> commandsConfig();

    TypedConfig<CutsceneConfig> cutsceneConfig();

    TypedConfig<DiscordConfig> discordConfig();

    TypedConfig<EnergyConfig> energyConfig();

    TypedConfig<MetricsConfig> metricsConfig();

    TypedConfig<OverloadConfig> overloadConfig();

    TypedConfig<ProtectionConfig> protectionConfig();

    TypedConfig<RepairConfig> repairConfig();

    TypedConfig<ResourcePackConfig> resourcePackConfig();

    TypedConfig<SalvageConfig> salvageConfig();

    TypedConfig<TipConfig> tipConfig();

    TypedConfig<TradeConfig> tradeConfig();

    TypedConfig<TreeFellerConfig> treeFellerConfig();

    TypedConfig<UpdaterConfig> updaterConfig();

    TypedConfig<WorldConfig> worldConfig();

    @Component.Factory
    interface Factory {
        CoreComponent create(@BindsInstance Core core, GuiceOwnedServices guice);
    }

}
