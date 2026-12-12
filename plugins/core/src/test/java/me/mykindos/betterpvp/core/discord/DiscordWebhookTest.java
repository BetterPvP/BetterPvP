package me.mykindos.betterpvp.core.discord;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import me.mykindos.betterpvp.core.discord.embeds.EmbedAuthor;
import me.mykindos.betterpvp.core.discord.embeds.EmbedField;
import me.mykindos.betterpvp.core.discord.embeds.EmbedFooter;
import me.mykindos.betterpvp.core.discord.embeds.EmbedObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A Discord message is posted to the webhook as Discord's JSON, embeds and all, off the calling thread. */
@DisplayName("The Discord webhook")
class DiscordWebhookTest {

    private final BlockingQueue<String> posted = new LinkedBlockingQueue<>();
    private HttpServer discord;
    private int status = 204;

    @BeforeEach
    void setUp() throws IOException {
        discord = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        discord.createContext("/hook", exchange -> {
            posted.add(exchange.getRequestMethod() + " " + exchange.getRequestHeaders().getFirst("Content-Type") + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            final byte[] body = "rate limited".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, status == 204 ? -1 : body.length);
            if (status != 204) {
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        discord.start();
    }

    @AfterEach
    void tearDown() {
        discord.stop(0);
    }

    @Test
    @DisplayName("a plain message is posted as JSON with its content, name, avatar and no embeds")
    void plainMessage() throws InterruptedException {
        webhook().send(DiscordMessage.builder().username("BetterPvP").messageContent("Server started")
                .avatarUrl("https://x/avatar.png").build());

        final String request = next();
        assertTrue(request.startsWith("POST application/json "));
        final JsonObject json = json(request);
        assertEquals("Server started", json.get("content").getAsString());
        assertEquals("BetterPvP", json.get("username").getAsString());
        assertEquals("https://x/avatar.png", json.get("avatar_url").getAsString());
        assertFalse(json.get("tts").getAsBoolean());
        assertFalse(json.has("embeds"));
    }

    @Test
    @DisplayName("embeds carry their colour as one number, footer, image, thumbnail, author and fields")
    void embeds() throws InterruptedException {
        webhook().send(DiscordMessage.builder().messageContent("Report").embed(EmbedObject.builder()
                .title("Kill").description("Steve killed Alex").url("https://x/kill")
                .color(new Color(0x12, 0x34, 0x56))
                .footer(new EmbedFooter("Season 4", "https://x/footer.png"))
                .image("https://x/image.png")
                .thumbnail("https://x/thumb.png")
                .author(new EmbedAuthor("Steve", "https://x/steve", "https://x/head.png"))
                .field(new EmbedField("Weapon", "Ancient Sword", true))
                .field(new EmbedField("Distance", "4 blocks", false))
                .build()).build());

        final JsonObject embed = json(next()).getAsJsonArray("embeds").get(0).getAsJsonObject();
        assertEquals("Kill", embed.get("title").getAsString());
        assertEquals("Steve killed Alex", embed.get("description").getAsString());
        assertEquals(0x123456, embed.get("color").getAsInt());
        assertEquals("Season 4", embed.getAsJsonObject("footer").get("text").getAsString());
        assertEquals("https://x/image.png", embed.getAsJsonObject("image").get("url").getAsString());
        assertEquals("https://x/thumb.png", embed.getAsJsonObject("thumbnail").get("url").getAsString());
        assertEquals("https://x/head.png", embed.getAsJsonObject("author").get("icon_url").getAsString());
        assertEquals(2, embed.getAsJsonArray("fields").size());
        assertTrue(embed.getAsJsonArray("fields").get(0).getAsJsonObject().get("inline").getAsBoolean());
        assertEquals("4 blocks", embed.getAsJsonArray("fields").get(1).getAsJsonObject().get("value").getAsString());
    }

    @Test
    @DisplayName("an embed without the optional parts leaves them out")
    void bareEmbed() throws InterruptedException {
        webhook().send(DiscordMessage.builder().embed(EmbedObject.builder().title("Plain").build()).build());

        final JsonObject embed = json(next()).getAsJsonArray("embeds").get(0).getAsJsonObject();
        assertFalse(embed.has("color"));
        assertFalse(embed.has("footer"));
        assertFalse(embed.has("author"));
        assertEquals(0, embed.getAsJsonArray("fields").size());
    }

    @Test
    @DisplayName("a refused post, or an unreachable webhook, doesn't stop later messages")
    void failures() throws InterruptedException {
        status = 429;
        webhook().send(DiscordMessage.builder().messageContent("first").build());
        assertNotNull(next());

        new DiscordWebhook("http://127.0.0.1:1/nowhere").send(DiscordMessage.builder().messageContent("lost").build());

        status = 204;
        webhook().send(DiscordMessage.builder().messageContent("after").build());
        assertEquals("after", json(next()).get("content").getAsString());
    }

    private DiscordWebhook webhook() {
        return new DiscordWebhook("http://127.0.0.1:" + discord.getAddress().getPort() + "/hook");
    }

    private String next() throws InterruptedException {
        final String request = posted.poll(10, TimeUnit.SECONDS);
        assertNotNull(request, "nothing was posted");
        return request;
    }

    private static JsonObject json(String request) {
        return JsonParser.parseString(request.substring(request.indexOf('{'))).getAsJsonObject();
    }
}
