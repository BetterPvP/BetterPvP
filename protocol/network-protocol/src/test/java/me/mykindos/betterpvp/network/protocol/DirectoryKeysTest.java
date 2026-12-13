package me.mykindos.betterpvp.network.protocol;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The directory's bucket and key names, which every server and service must spell the same way, and its records. */
class DirectoryKeysTest {

    private static final UUID INSTANCE = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void eachBucketIsNamedAfterTheNetworksPrefix() {
        assertEquals("bpvp-instances", DirectoryKeys.instances("bpvp"));
        assertEquals("bpvp-servers", DirectoryKeys.servers("bpvp"));
        assertEquals("bpvp-reserved", DirectoryKeys.reserved("bpvp"));
        assertEquals("bpvp-arrivals", DirectoryKeys.arrivals("bpvp"));
        assertEquals("bpvp-hosts", DirectoryKeys.hosts("bpvp"));
        assertEquals("bpvp-leases", DirectoryKeys.leases("bpvp"));
        assertEquals("bpvp-labels", DirectoryKeys.labels("bpvp"));
        assertEquals("bpvp-duties", DirectoryKeys.duties("bpvp"));
    }

    @Test
    void anInstanceKeyIsItsSiteOwnerAndIdAndCanBeMatchedEitherWay() {
        assertEquals("camp=3Anorth.42." + INSTANCE, DirectoryKeys.instance("camp:north", 42, INSTANCE));
        assertEquals("camp=3Anorth.42.*", DirectoryKeys.instancesOf("camp:north", 42));
        assertEquals("*.*." + INSTANCE, DirectoryKeys.instanceById(INSTANCE));
    }

    @Test
    void aTokenKeepsSafeCharactersAndEscapesEveryOtherByte() {
        assertEquals("Spawn_1-a", DirectoryKeys.token("Spawn_1-a"));
        assertEquals("a=2Eb=20c=2A", DirectoryKeys.token("a.b c*"));
        assertEquals("=C3=A9", DirectoryKeys.token("é"), "each UTF-8 byte is escaped on its own");
        assertEquals("=3D", DirectoryKeys.token("="), "the escape character is escaped too, so tokens never collide");
    }

    @Test
    void aDirectoryRecordIsAFlatObjectOfStrings() throws IOException {
        final EnvelopeCodec codec = new EnvelopeCodec();
        final Map<String, String> record = Map.of("server", "camp-1", "players", "3");

        assertEquals(record, codec.decodeFields(codec.encodeFields(record)));
        assertThrows(IOException.class, () -> codec.decodeFields("[1,2]".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void anEnvelopeNeedsATopicAndAMissingPayloadReadsAsEmpty() throws IOException {
        final EnvelopeCodec codec = new EnvelopeCodec();

        assertEquals(Map.of(), codec.decode("{\"topic\":\"server.join\"}".getBytes(StandardCharsets.UTF_8)).getPayload());
        assertEquals("An envelope arrived without a topic", assertThrows(IOException.class,
                () -> codec.decode("{\"payload\":{}}".getBytes(StandardCharsets.UTF_8))).getMessage());
    }
}
