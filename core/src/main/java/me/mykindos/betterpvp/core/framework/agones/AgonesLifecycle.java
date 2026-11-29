package me.mykindos.betterpvp.core.framework.agones;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;

import java.util.concurrent.TimeUnit;

/**
 * Tells Agones when this server is ready, that it is still alive, and how much room it has. Camp servers report
 * camps as the {@code camp-slots} counter, every other role reports players as {@code players}.
 */
@BPvPListener
@Singleton
public class AgonesLifecycle implements Listener {

    private final GameServerSdk sdk;
    private final TypedConfig<AgonesConfig> agonesConfig;
    private final RoleGate roleGate;

    private boolean ready;
    private boolean finished;
    private int campsHosted;
    private int campCapacity = -1;
    private long publishedCount = -1;
    private long publishedCapacity = -1;
    private volatile boolean resend;

    @Inject
    public AgonesLifecycle(GameServerSdk sdk, RoleGate roleGate, TypedConfig<AgonesConfig> agonesConfig) {
        this.sdk = sdk;
        this.roleGate = roleGate;
        this.agonesConfig = agonesConfig;
    }

    /**
     * Paper calls this once every plugin has enabled and the worlds are loaded.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerLoad(ServerLoadEvent event) {
        if (!sdk.isEnabled() || event.getType() != ServerLoadEvent.LoadType.STARTUP) {
            return;
        }

        sdk.setLabel("role", roleGate.getRole().getId());
        publishCapacity();
        sdk.ready();
        ready = true;
    }

    @EventHandler
    public void onCampSlotsChanged(CampSlotsChangedEvent event) {
        campsHosted = event.getHosted();
        campCapacity = event.getCapacity();
        publishCapacity();
    }

    @UpdateEvent(delay = 2000)
    public void heartbeat() {
        if (!ready) {
            return;
        }
        sdk.health();
        publishCapacity();
    }

    /**
     * Tells Agones this server is finished. Waits briefly, since it runs while the server stops.
     */
    public void shutdown() {
        if (!sdk.isEnabled() || finished) {
            return;
        }
        finished = true;
        ready = false;
        sdk.shutdown().completeOnTimeout(false, 2, TimeUnit.SECONDS).join();
    }

    private void publishCapacity() {
        if (!sdk.isEnabled()) {
            return;
        }

        final boolean camp = roleGate.getRole() == ServerRole.CAMP;
        final long count = camp ? campsHosted : Bukkit.getOnlinePlayers().size();
        final long capacity = camp ? (campCapacity < 0 ? agonesConfig.get().getCampSlots() : campCapacity) : Bukkit.getMaxPlayers();
        if (!resend && count == publishedCount && capacity == publishedCapacity) {
            return;
        }

        publishedCount = count;
        publishedCapacity = capacity;
        resend = false;
        sdk.setCounter(camp ? "camp-slots" : "players", count, capacity).whenComplete((sent, failure) -> {
            if (failure != null || !Boolean.TRUE.equals(sent)) {
                resend = true;
            }
        });
    }

    /**
     * How many camps a camp server holds at once.
     */
    public int getCampSlots() {
        return agonesConfig.get().getCampSlots();
    }

}
