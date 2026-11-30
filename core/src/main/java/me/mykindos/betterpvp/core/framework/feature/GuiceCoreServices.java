package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Injector;
import java.util.function.Supplier;
import me.mykindos.betterpvp.core.chat.network.NetworkChannels;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatLeaderboard;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatStatsRepository;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.world.site.Placement;

/**
 * {@link GuiceOwnedServices} answered from core's Guice injector. Core builds this before the injector exists, so
 * each service is looked up when it is first asked for.
 */
public final class GuiceCoreServices implements GuiceOwnedServices {

    private final Supplier<Injector> injector;

    public GuiceCoreServices(Supplier<Injector> injector) {
        this.injector = injector;
    }

    @Override
    public AgonesLifecycle agonesLifecycle() {
        return guice().getInstance(AgonesLifecycle.class);
    }

    @Override
    public CannonService cannonService() {
        return guice().getInstance(CannonService.class);
    }

    @Override
    public EndlessQuiverAbility endlessQuiverAbility() {
        return guice().getInstance(EndlessQuiverAbility.class);
    }

    @Override
    public GlobalCombatLeaderboard globalCombatLeaderboard() {
        return guice().getInstance(GlobalCombatLeaderboard.class);
    }

    @Override
    public GlobalCombatStatsRepository globalCombatStatsRepository() {
        return guice().getInstance(GlobalCombatStatsRepository.class);
    }

    @Override
    public InviteHandler inviteHandler() {
        return guice().getInstance(InviteHandler.class);
    }

    @Override
    public NetworkChannels networkChannels() {
        return guice().getInstance(NetworkChannels.class);
    }

    @Override
    public NetworkRoster networkRoster() {
        return guice().getInstance(NetworkRoster.class);
    }

    @Override
    public OfflineMessagesHandler offlineMessagesHandler() {
        return guice().getInstance(OfflineMessagesHandler.class);
    }

    @Override
    public Placement placement() {
        return guice().getInstance(Placement.class);
    }

    @Override
    public SocketableRegistry socketableRegistry() {
        return guice().getInstance(SocketableRegistry.class);
    }

    private Injector guice() {
        final Injector guice = injector.get();
        if (guice == null) {
            throw new IllegalStateException("A Guice-built core service was asked for before core's injector exists");
        }
        return guice;
    }

}
