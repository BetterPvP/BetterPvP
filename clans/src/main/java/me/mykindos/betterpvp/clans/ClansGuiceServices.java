package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.alert.ClanAlerts;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.fatigue.RespawnHoldService;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;

/**
 * The Clans services that Guice builds, for the features on Dagger.
 */
public interface ClansGuiceServices {

    ClanAlerts clanAlerts();

    ClanBank clanBank();

    ClanInventories clanInventories();

    ClanManager clanManager();

    ClanWriter clanWriter();

    RespawnHoldService respawnHoldService();

    ClansSceneObjectFactory sceneObjectFactory();

}
