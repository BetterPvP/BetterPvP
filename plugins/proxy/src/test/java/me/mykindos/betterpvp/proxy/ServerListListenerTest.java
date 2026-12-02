package me.mykindos.betterpvp.proxy;

import com.velocitypowered.api.event.proxy.ProxyPingEvent;
import com.velocitypowered.api.proxy.InboundConnection;
import com.velocitypowered.api.proxy.server.ServerPing;
import com.velocitypowered.api.util.Favicon;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceState;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("The server list entry")
class ServerListListenerTest {

    @TempDir
    Path dataDirectory;

    @Test
    @DisplayName("shows no icon, even when the proxy folder has one")
    void noIcon() throws Exception {
        final ServerListListener listener = new ServerListListener(new MaintenanceState(), ProxyConfig.load(dataDirectory));
        final ServerPing ping = ServerPing.builder()
                .version(new ServerPing.Version(773, "1.21.10"))
                .description(Component.text("Velocity"))
                .favicon(new Favicon("data:image/png;base64,AAAA"))
                .build();
        final ProxyPingEvent event = new ProxyPingEvent(connection(), ping);

        listener.onPing(event);

        assertTrue(event.getPing().getFavicon().isEmpty());
    }

    private static InboundConnection connection() {
        return (InboundConnection) Proxy.newProxyInstance(InboundConnection.class.getClassLoader(),
                new Class<?>[]{InboundConnection.class}, (proxy, method, args) -> null);
    }
}
