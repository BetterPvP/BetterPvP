package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.world.content.WorldContentService;

/**
 * The core services other plugins may use. A plugin's Dagger component depends on this, so anything not listed
 * here is out of reach.
 */
public interface CoreServices {

    ClientManager clientManager();

    CommandManager commandManager();

    Database database();

    Ledger ledger();

    UpdateEventExecutor updateEventExecutor();

    ItemFactory itemFactory();

    ItemRegistry itemRegistry();

    RuneSlotDistributionRegistry runeSlotDistributionRegistry();

    PurityReforgeBiasRegistry purityReforgeBiasRegistry();

    SceneObjectFactoryManager sceneObjectFactoryManager();

    SceneObjectRegistry sceneObjectRegistry();

    WorldContentService worldContentService();

    LeaderboardManager leaderboardManager();

    TipManager tipManager();

    AchievementManager achievementManager();

}
