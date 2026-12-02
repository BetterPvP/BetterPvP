package me.mykindos.betterpvp.game.impl.domination;

import dagger.BindsInstance;
import dagger.Subcomponent;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.match.Match;
import me.mykindos.betterpvp.game.framework.match.MatchScope;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.module.powerup.PowerupManager;
import me.mykindos.betterpvp.game.impl.domination.controller.GameController;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;

/**
 * One match of Domination.
 */
@MatchScope
@Subcomponent(modules = DominationMatchModule.class)
public interface DominationMatch extends Match {

    GameController gameController();

    PowerupManager powerupManager();

    // Gems are built when a powerup spawns, so they take these from here
    GamePlugin plugin();

    StatManager statManager();

    /**
     * Gives the configuration this match's attributes and registers them.
     */
    void inject(DominationConfiguration configuration);

    @Subcomponent.Factory
    interface Factory {
        DominationMatch create(@BindsInstance Domination game);
    }

}
