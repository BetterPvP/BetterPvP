package me.mykindos.betterpvp.game.impl.domination;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.game.impl.domination.listener.DominationListener;
import me.mykindos.betterpvp.game.impl.domination.listener.DominationSidebarListener;
import me.mykindos.betterpvp.game.impl.domination.model.DominationConfiguration;
import org.bukkit.event.Listener;

@Module
interface DominationMatchModule {

    @Provides
    static DominationConfiguration configuration(Domination game) {
        return game.getConfiguration();
    }

    @Binds
    @IntoSet
    Listener domination(DominationListener listener);

    @Binds
    @IntoSet
    Listener sidebar(DominationSidebarListener listener);

}
