package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.map.MapZoneStyleRegistry;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;

/**
 * The Clans services that Guice builds, for the features on Dagger.
 */
public interface ClansGuiceServices {

    ClanBank clanBank();

    ClanInventories clanInventories();

    ClanManager clanManager();

    MapZoneStyleRegistry mapZoneStyleRegistry();

    ClansSceneObjectFactory sceneObjectFactory();

}
