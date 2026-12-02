package me.mykindos.betterpvp.proxy.resourcepack;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.kyori.adventure.resource.ResourcePackInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Reading a pack release manifest")
class PackReleaseTest {

    private static final String MANIFEST = """
            {
              "channel": "staging",
              "version": "20261017-194014-368e41e7",
              "released_at": "2026-10-17T19:40:14Z",
              "packs": [
                {
                  "name": "core",
                  "id": "1b4e28ba-2fa1-11d2-883f-0016d3cca427",
                  "sha1": "da39a3ee5e6b4b0d3255bfef95601890afd80709",
                  "size": 8,
                  "url": "https://packs.example/p/da39a3ee5e6b4b0d3255bfef95601890afd80709.zip"
                }
              ],
              "glyphs": {}
            }
            """;

    @Test
    @DisplayName("each pack keeps the url the client downloads it from")
    void packUrl() throws Exception {
        final PackRelease release = new ObjectMapper().readValue(MANIFEST, PackRelease.class);
        final ResourcePackInfo info = release.getPacks().getFirst().toInfo();

        assertEquals("20261017-194014-368e41e7", release.getVersion());
        assertEquals(UUID.fromString("1b4e28ba-2fa1-11d2-883f-0016d3cca427"), info.id());
        assertEquals(URI.create("https://packs.example/p/da39a3ee5e6b4b0d3255bfef95601890afd80709.zip"), info.uri());
        assertEquals("da39a3ee5e6b4b0d3255bfef95601890afd80709", info.hash());
    }
}
