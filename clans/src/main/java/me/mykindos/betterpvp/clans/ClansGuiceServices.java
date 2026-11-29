package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;

/**
 * The Clans services that Guice builds, for the features on Dagger.
 */
public interface ClansGuiceServices {

    ClanManager clanManager();

    ClansSceneObjectFactory sceneObjectFactory();

}
