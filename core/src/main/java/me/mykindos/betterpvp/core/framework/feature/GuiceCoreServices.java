package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.cooldowns.persistent.PersistentCooldownService;
import me.mykindos.betterpvp.core.cutscene.CutsceneManager;
import me.mykindos.betterpvp.core.cutscene.CutsceneRegistry;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.quest.QuestManager;
import me.mykindos.betterpvp.core.quest.ScopeResolver;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.tips.TipManager;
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
    public CannonService cannonService() {
        return injector.getInstance(CannonService.class);
    }

    @Override
    public ClientManager clientManager() {
        return injector.getInstance(ClientManager.class);
    }

    @Override
    public CommandManager commandManager() {
        return injector.getInstance(CommandManager.class);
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
    public CutsceneManager cutsceneManager() {
        return injector.getInstance(CutsceneManager.class);
    }

    @Override
    public CutsceneRegistry cutsceneRegistry() {
        return injector.getInstance(CutsceneRegistry.class);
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
    public ItemFactory itemFactory() {
        return injector.getInstance(ItemFactory.class);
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
    public PersistentCooldownService persistentCooldownService() {
        return injector.getInstance(PersistentCooldownService.class);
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
    public TipManager tipManager() {
        return injector.getInstance(TipManager.class);
    }

    @Override
    public UpdateEventExecutor updateEventExecutor() {
        return injector.getInstance(UpdateEventExecutor.class);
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
