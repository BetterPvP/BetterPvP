package me.mykindos.betterpvp.proxy.network;

import me.mykindos.betterpvp.network.protocol.ServerKicks;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Telling a server going away from a deliberate kick")
class KickReasonsTest {

    @Test
    @DisplayName("a kick marked as closing means the server is going away")
    void closingKick() {
        assertTrue(KickReasons.serverIsGoingAway(Optional.of(
                Component.translatable(ServerKicks.CLOSING, "Server closed"))));
    }

    @Test
    @DisplayName("a dropped connection means the server is going away")
    void droppedConnection() {
        assertTrue(KickReasons.serverIsGoingAway(Optional.empty()));
    }

    @Test
    @DisplayName("a staff kick or a ban is deliberate")
    void deliberateKicks() {
        assertFalse(KickReasons.serverIsGoingAway(Optional.of(Component.text("You were kicked by staff"))));
        assertFalse(KickReasons.serverIsGoingAway(Optional.of(Component.translatable("core.punish.banned"))));
    }
}
