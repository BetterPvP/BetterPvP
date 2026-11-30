package me.mykindos.betterpvp.game.impl.ctf;

import dagger.BindsInstance;
import dagger.Subcomponent;
import me.mykindos.betterpvp.game.framework.match.Match;
import me.mykindos.betterpvp.game.framework.match.MatchScope;
import me.mykindos.betterpvp.game.framework.module.powerup.PowerupManager;
import me.mykindos.betterpvp.game.impl.ctf.controller.GameController;
import me.mykindos.betterpvp.game.impl.ctf.controller.SuddenDeathTimer;
import me.mykindos.betterpvp.game.impl.ctf.model.CTFConfiguration;

/**
 * One match of Capture The Flag.
 */
@MatchScope
@Subcomponent(modules = CtfMatchModule.class)
public interface CtfMatch extends Match {

    GameController gameController();

    SuddenDeathTimer suddenDeathTimer();

    PowerupManager powerupManager();

    /**
     * Gives the configuration this match's attributes and registers them.
     */
    void inject(CTFConfiguration configuration);

    @Subcomponent.Factory
    interface Factory {
        CtfMatch create(@BindsInstance CaptureTheFlag game);
    }

}
