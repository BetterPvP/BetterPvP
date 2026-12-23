package me.mykindos.betterpvp.smoke;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Not a check: starts the server and has the real client in tests/client-view play a scene on it. */
@Tag("client-view")
class ClientViewTest {

    @Test
    void playScene() throws Exception {
        final SmokeServer server = SmokeServer.get();
        // So a scene can set itself up with vanilla commands
        server.console("minecraft:op Viewer");
        final ProcessBuilder client = new ProcessBuilder(System.getProperty("view.gradlew"),
                "-p", System.getProperty("view.project"), "runClientGameTest", "--console=plain").inheritIO();
        client.environment().put("BPVP_VIEW_SERVER", server.host() + ":" + server.port());
        client.environment().put("BPVP_VIEW_SCENE", System.getProperty("view.scene"));
        client.environment().put("BPVP_VIEW_OUT", System.getProperty("view.out"));
        assertEquals(0, client.start().waitFor(), "The client failed, its output is above");
    }
}
