package me.mykindos.betterpvp.game.impl.ctf;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.game.impl.ctf.listener.CTFSidebarListener;
import me.mykindos.betterpvp.game.impl.ctf.listener.FlagHolderListener;
import me.mykindos.betterpvp.game.impl.ctf.listener.FlagInteractionListener;
import me.mykindos.betterpvp.game.impl.ctf.listener.FlagTicker;
import me.mykindos.betterpvp.game.impl.ctf.listener.SuddenDeathListener;
import me.mykindos.betterpvp.game.impl.ctf.model.CTFConfiguration;
import org.bukkit.event.Listener;

@Module
interface CtfMatchModule {

    @Provides
    static CTFConfiguration configuration(CaptureTheFlag game) {
        return game.getConfiguration();
    }

    @Binds
    @IntoSet
    Listener flagInteraction(FlagInteractionListener listener);

    @Binds
    @IntoSet
    Listener flagHolder(FlagHolderListener listener);

    @Binds
    @IntoSet
    Listener suddenDeath(SuddenDeathListener listener);

    @Binds
    @IntoSet
    Listener sidebar(CTFSidebarListener listener);

    @Binds
    @IntoSet
    Listener flagTicker(FlagTicker listener);

}
