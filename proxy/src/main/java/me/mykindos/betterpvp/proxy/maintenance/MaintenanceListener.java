package me.mykindos.betterpvp.proxy.maintenance;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;

/** Turns away everyone but staff and allowed players while maintenance is on, including those already online. */
public class MaintenanceListener {

    private final ProxyServer proxy;
    private final MaintenanceState state;

    public MaintenanceListener(ProxyServer proxy, MaintenanceState state) {
        this.proxy = proxy;
        this.state = state;
        state.onClosed(this::disconnectOthers);
    }

    /** A name that only pretends to be staff here still fails Mojang's check after this. */
    @Subscribe(priority = Short.MAX_VALUE)
    public void onPreLogin(PreLoginEvent event) {
        if (!state.admits(event.getUsername())) {
            event.setResult(PreLoginEvent.PreLoginComponentResult.denied(Component.translatable("proxy.maintenance.kick")));
        }
    }

    private void disconnectOthers() {
        for (Player player : proxy.getAllPlayers()) {
            if (!state.admits(player.getUsername())) {
                player.disconnect(Component.translatable("proxy.maintenance.kick"));
            }
        }
    }
}
