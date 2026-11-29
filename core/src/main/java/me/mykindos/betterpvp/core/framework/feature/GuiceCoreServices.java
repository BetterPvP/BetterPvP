package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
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
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSites;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;

/**
 * {@link CoreServices} answered from core's Guice injector.
 */
@Singleton
public class GuiceCoreServices implements CoreServices {

    private final Injector injector;

    @Inject
    GuiceCoreServices(Injector injector) {
        this.injector = injector;
    }

    @Override
    public AchievementManager achievementManager() {
        return injector.getInstance(AchievementManager.class);
    }

    @Override
    public BlockTagManager blockTagManager() {
        return injector.getInstance(BlockTagManager.class);
    }

    @Override
    public CannonService cannonService() {
        return injector.getInstance(CannonService.class);
    }

    @Override
    public ClientManager clientManager() {
        return injector.getInstance(ClientManager.class);
    }

    @Override
    public CombatFeaturesService combatFeaturesService() {
        return injector.getInstance(CombatFeaturesService.class);
    }

    @Override
    public CommandManager commandManager() {
        return injector.getInstance(CommandManager.class);
    }

    @Override
    public ComponentLookupService componentLookupService() {
        return injector.getInstance(ComponentLookupService.class);
    }

    @Override
    public ConversationManager conversationManager() {
        return injector.getInstance(ConversationManager.class);
    }

    @Override
    public CooldownManager cooldownManager() {
        return injector.getInstance(CooldownManager.class);
    }

    @Override
    public Core core() {
        return injector.getInstance(Core.class);
    }

    @Override
    public CraftingRecipeRegistry craftingRecipeRegistry() {
        return injector.getInstance(CraftingRecipeRegistry.class);
    }

    @Override
    public CutsceneManager cutsceneManager() {
        return injector.getInstance(CutsceneManager.class);
    }

    @Override
    public CutsceneRegistry cutsceneRegistry() {
        return injector.getInstance(CutsceneRegistry.class);
    }

    @Override
    public DamageLogManager damageLogManager() {
        return injector.getInstance(DamageLogManager.class);
    }

    @Override
    public Database database() {
        return injector.getInstance(Database.class);
    }

    @Override
    public EffectManager effectManager() {
        return injector.getInstance(EffectManager.class);
    }

    @Override
    public EndlessQuiverAbility endlessQuiverAbility() {
        return injector.getInstance(EndlessQuiverAbility.class);
    }

    @Override
    public EnergyService energyService() {
        return injector.getInstance(EnergyService.class);
    }

    @Override
    public EntityHealthService entityHealthService() {
        return injector.getInstance(EntityHealthService.class);
    }

    @Override
    public GlobalBlockBreakRules globalBlockBreakRules() {
        return injector.getInstance(GlobalBlockBreakRules.class);
    }

    @Override
    public GlobalCombatLeaderboard globalCombatLeaderboard() {
        return injector.getInstance(GlobalCombatLeaderboard.class);
    }

    @Override
    public GlobalCombatStatsRepository globalCombatStatsRepository() {
        return injector.getInstance(GlobalCombatStatsRepository.class);
    }

    @Override
    public GuiScreens guiScreens() {
        return injector.getInstance(GuiScreens.class);
    }

    @Override
    public ItemAccessService itemAccessService() {
        return injector.getInstance(ItemAccessService.class);
    }

    @Override
    public ItemFactory itemFactory() {
        return injector.getInstance(ItemFactory.class);
    }

    @Override
    public ItemModelOverrideService itemModelOverrideService() {
        return injector.getInstance(ItemModelOverrideService.class);
    }

    @Override
    public ItemRegistry itemRegistry() {
        return injector.getInstance(ItemRegistry.class);
    }

    @Override
    public LeaderboardManager leaderboardManager() {
        return injector.getInstance(LeaderboardManager.class);
    }

    @Override
    public Ledger ledger() {
        return injector.getInstance(Ledger.class);
    }

    @Override
    public LootSessionController lootSessionController() {
        return injector.getInstance(LootSessionController.class);
    }

    @Override
    public LootTableRegistry lootTableRegistry() {
        return injector.getInstance(LootTableRegistry.class);
    }

    @Override
    public PersistentCooldownService persistentCooldownService() {
        return injector.getInstance(PersistentCooldownService.class);
    }

    @Override
    public PlayerDataFlushes playerDataFlushes() {
        return injector.getInstance(PlayerDataFlushes.class);
    }

    @Override
    public PropertyMapper propertyMapper() {
        return injector.getInstance(PropertyMapper.class);
    }

    @Override
    public PurityReforgeBiasRegistry purityReforgeBiasRegistry() {
        return injector.getInstance(PurityReforgeBiasRegistry.class);
    }

    @Override
    public QuestManager questManager() {
        return injector.getInstance(QuestManager.class);
    }

    @Override
    public QuestPrimitiveHandlers questPrimitiveHandlers() {
        return injector.getInstance(QuestPrimitiveHandlers.class);
    }

    @Override
    public RecipeRegistries recipeRegistries() {
        return injector.getInstance(RecipeRegistries.class);
    }

    @Override
    public RuneSlotDistributionRegistry runeSlotDistributionRegistry() {
        return injector.getInstance(RuneSlotDistributionRegistry.class);
    }

    @Override
    public SceneInteractionRegistry sceneInteractionRegistry() {
        return injector.getInstance(SceneInteractionRegistry.class);
    }

    @Override
    public SceneObjectFactoryManager sceneObjectFactoryManager() {
        return injector.getInstance(SceneObjectFactoryManager.class);
    }

    @Override
    public SceneObjectRegistry sceneObjectRegistry() {
        return injector.getInstance(SceneObjectRegistry.class);
    }

    @Override
    public ScopeResolver scopeResolver() {
        return injector.getInstance(ScopeResolver.class);
    }

    @Override
    public TemperService temperService() {
        return injector.getInstance(TemperService.class);
    }

    @Override
    public ThrowableHandler throwableHandler() {
        return injector.getInstance(ThrowableHandler.class);
    }

    @Override
    public TipManager tipManager() {
        return injector.getInstance(TipManager.class);
    }

    @Override
    public TreeFellerInteraction treeFellerInteraction() {
        return injector.getInstance(TreeFellerInteraction.class);
    }

    @Override
    public UpdateEventExecutor updateEventExecutor() {
        return injector.getInstance(UpdateEventExecutor.class);
    }

    @Override
    public WorldBlockHandler worldBlockHandler() {
        return injector.getInstance(WorldBlockHandler.class);
    }

    @Override
    public WorldContentService worldContentService() {
        return injector.getInstance(WorldContentService.class);
    }

    @Override
    public WorldSites worldSites() {
        return injector.getInstance(WorldSites.class);
    }

    @Override
    public ZoneManager zoneManager() {
        return injector.getInstance(ZoneManager.class);
    }

}
