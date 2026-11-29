package me.mykindos.betterpvp.core.framework.feature;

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
 * The core services other plugins may use. A plugin's Dagger component depends on this, so anything not listed
 * here is out of reach.
 */
public interface CoreServices {

    AchievementManager achievementManager();

    CannonService cannonService();

    ClientManager clientManager();

    CommandManager commandManager();

    ConversationManager conversationManager();

    CooldownManager cooldownManager();

    CutsceneManager cutsceneManager();

    CutsceneRegistry cutsceneRegistry();

    Database database();

    EffectManager effectManager();

    ItemFactory itemFactory();

    ItemRegistry itemRegistry();

    LeaderboardManager leaderboardManager();

    Ledger ledger();

    PersistentCooldownService persistentCooldownService();

    PurityReforgeBiasRegistry purityReforgeBiasRegistry();

    QuestManager questManager();

    QuestPrimitiveHandlers questPrimitiveHandlers();

    RuneSlotDistributionRegistry runeSlotDistributionRegistry();

    SceneInteractionRegistry sceneInteractionRegistry();

    SceneObjectFactoryManager sceneObjectFactoryManager();

    SceneObjectRegistry sceneObjectRegistry();

    ScopeResolver scopeResolver();

    TipManager tipManager();

    UpdateEventExecutor updateEventExecutor();

    WorldContentService worldContentService();

    WorldSites worldSites();

    ZoneManager zoneManager();

}
