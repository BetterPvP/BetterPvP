package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.Message;
import lombok.extern.java.Log;
import me.mykindos.betterpvp.clans.protocol.ClanMembership;
import me.mykindos.betterpvp.clans.protocol.ClanTopics;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.Subjects;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.logging.Level;

/** Asks the Clans service over NATS. */
@Log
public class NatsMemberships implements Memberships {

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final Connection connection;
    private final String prefix;
    private final String realm;
    private final Duration timeout;

    public NatsMemberships(Connection connection, String prefix, String realm, Duration timeout) {
        this.connection = connection;
        this.prefix = prefix;
        this.realm = realm;
        this.timeout = timeout;
    }

    @Override
    public OptionalLong clanOf(UUID player) {
        final NetworkEnvelope request = new NetworkEnvelope(ClanTopics.MEMBERSHIP, "placement",
                UUID.randomUUID().toString(), false,
                Map.of(ClanMembership.PLAYER, player.toString(), ClanMembership.REALM, realm));
        try {
            final Message reply = connection.request(Subjects.bus(prefix, ClanTopics.MEMBERSHIP),
                    codec.encode(request), timeout);
            if (reply == null) {
                log.warning("The Clans service did not say which clan " + player + " is in");
                return OptionalLong.empty();
            }
            final String clan = codec.decode(reply.getData()).getPayload().get(ClanMembership.CLAN);
            return clan == null ? OptionalLong.empty() : OptionalLong.of(Long.parseLong(clan));
        } catch (IOException | RuntimeException exception) {
            log.log(Level.WARNING, "Could not ask the Clans service which clan " + player + " is in", exception);
            return OptionalLong.empty();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return OptionalLong.empty();
        }
    }
}
