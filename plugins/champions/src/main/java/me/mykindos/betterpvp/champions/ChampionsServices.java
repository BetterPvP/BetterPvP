package me.mykindos.betterpvp.champions;

import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.screen.SkillScreens;
import me.mykindos.betterpvp.champions.champions.npc.KitSelectorListener;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;

/**
 * The Champions services other plugins may use. A plugin's Dagger component depends on this rather than on
 * {@link ChampionsComponent}, because Dagger won't let one singleton component depend on another.
 */
public interface ChampionsServices {

    RoleManager roleManager();

    BuildManager buildManager();

    SkillScreens skillScreens();

    KitSelectorListener kitSelectorListener();

}
