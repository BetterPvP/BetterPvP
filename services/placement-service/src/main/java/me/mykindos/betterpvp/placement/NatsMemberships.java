package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.Message;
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

/** Asks the Clans service over NATS. */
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
    public OptionalLong clanOf(UUID player) throws MembershipUnknownException {
        final NetworkEnvelope request = new NetworkEnvelope(ClanTopics.MEMBERSHIP, "placement",
                UUID.randomUUID().toString(), false,
                Map.of(ClanMembership.PLAYER, player.toString(), ClanMembership.REALM, realm));
        try {
            final Message reply = connection.request(Subjects.bus(prefix, ClanTopics.MEMBERSHIP),
                    codec.encode(request), timeout);
            if (reply == null) {
                throw new MembershipUnknownException("The Clans service did not say which clan " + player + " is in");
            }
            final String clan = codec.decode(reply.getData()).getPayload().get(ClanMembership.CLAN);
            return clan == null ? OptionalLong.empty() : OptionalLong.of(Long.parseLong(clan));
        } catch (IOException | RuntimeException exception) {
            throw new MembershipUnknownException("Could not ask the Clans service which clan " + player + " is in",
                    exception);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new MembershipUnknownException("Interrupted asking which clan " + player + " is in", interrupted);
        }
    }
}
