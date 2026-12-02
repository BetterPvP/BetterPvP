package me.mykindos.betterpvp.proxy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The proxy's public address")
class ProxyConfigTest {

    @Test
    @DisplayName("reads a host and port")
    void hostAndPort() {
        assertEquals(Optional.of(InetSocketAddress.createUnresolved("betterpvp.net", 25570)),
                ProxyConfig.parseAddress("betterpvp.net:25570"));
    }

    @Test
    @DisplayName("defaults to port 25565")
    void defaultPort() {
        assertEquals(Optional.of(InetSocketAddress.createUnresolved("betterpvp.net", 25565)),
                ProxyConfig.parseAddress(" betterpvp.net "));
    }

    @Test
    @DisplayName("is absent when blank or unreadable, so players are disconnected as before")
    void absent() {
        assertEquals(Optional.empty(), ProxyConfig.parseAddress(""));
        assertEquals(Optional.empty(), ProxyConfig.parseAddress(null));
        assertEquals(Optional.empty(), ProxyConfig.parseAddress("betterpvp.net:port"));
    }
}
