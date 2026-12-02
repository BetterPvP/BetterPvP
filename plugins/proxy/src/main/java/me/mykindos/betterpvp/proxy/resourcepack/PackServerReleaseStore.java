package me.mykindos.betterpvp.proxy.resourcepack;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Reads a channel's release straight from the pack server's public manifest, for a proxy whose database the pack
 * server does not write to.
 */
public final class PackServerReleaseStore implements PackReleaseStore {

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String server;

    public PackServerReleaseStore(String server) {
        this.server = server;
    }

    @Override
    public Optional<PackRelease> latest(String channel) throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(URI.create(server + "/manifest/" + channel + ".json"))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        final HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 404) {
            return Optional.empty();
        }
        if (response.statusCode() != 200) {
            throw new IOException("Pack server answered " + response.statusCode() + " for channel " + channel);
        }
        return Optional.ofNullable(mapper.readValue(response.body(), PackRelease.class));
    }

}
