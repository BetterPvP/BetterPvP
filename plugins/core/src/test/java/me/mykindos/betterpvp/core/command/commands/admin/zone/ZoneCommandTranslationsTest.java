package me.mykindos.betterpvp.core.command.commands.admin.zone;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The {@code /zone} commands speak the player's language: replies and descriptions are translation keys, and every one
 * of those keys is in all twelve locales.
 */
class ZoneCommandTranslationsTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\d+}");

    private PlayerMock admin;
    private Client adminClient;
    private ZoneCommand zone;

    @BeforeEach
    void setUp() {
        admin = MockBukkit.mock().addPlayer("Admin");
        final String id = admin.getUniqueId().toString();
        adminClient = new Client(1, new Gamer(1, id), id, "Admin", Rank.ADMIN);
        final ClientManager clients = mock(ClientManager.class);
        final ZoneDiscoveryService discoveries = mock(ZoneDiscoveryService.class);
        final ZoneManager zones = mock(ZoneManager.class);
        final Core core = mock(Core.class);
        zone = new ZoneCommand(new ZoneListSubCommand(zones),
                new ZoneDiscoverySubCommand(new ZoneDiscoveryListSubCommand(clients, discoveries, zones, core),
                        new ZoneDiscoveryAddSubCommand(clients, discoveries, zones, core),
                        new ZoneDiscoveryRemoveSubCommand(clients, discoveries, zones, core),
                        new ZoneDiscoveryResetSubCommand(clients, discoveries, zones, core)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void repliesAreTranslationKeysUnderTheZonesPrefix() {
        zone.execute(admin, adminClient);
        zone.getSubCommand("list").orElseThrow().execute(admin, adminClient);
        zone.getSubCommand("discovery").orElseThrow().getSubCommand("add").orElseThrow()
                .execute(admin, adminClient, "Alex", "spawn:nowhere");

        assertEquals(List.of("core.prefix.zones", "core.command.zone.usage"), keys(admin.nextComponentMessage()));
        assertEquals(List.of("core.prefix.zones", "core.command.zone.list.none"), keys(admin.nextComponentMessage()));
        assertEquals(List.of("core.prefix.zones", "core.command.zone.unknown_zone"), keys(admin.nextComponentMessage()));
    }

    @Test
    void everyDescriptionIsAnEnglishKey() throws IOException {
        final Properties english = bundle("en");
        final List<ICommand> commands = new ArrayList<>(List.of(zone));
        commands.addAll(zone.getSubCommands());
        commands.addAll(zone.getSubCommand("discovery").orElseThrow().getSubCommands());

        assertEquals(7, commands.size());
        for (ICommand command : commands) {
            assertTrue(command.getDescription().startsWith("core.command.zone."), command.getName());
            assertNotNull(english.getProperty(command.getDescription()), command.getDescription());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    void everyZoneKeyIsInEveryLocale(String locale) throws IOException {
        final Properties english = bundle("en");
        final Properties translated = bundle(locale);
        final List<String> keys = english.stringPropertyNames().stream()
                .filter(key -> key.startsWith("core.command.zone.") || key.equals("core.prefix.zones"))
                .sorted()
                .toList();

        assertEquals(21, keys.size());
        for (String key : keys) {
            final String value = translated.getProperty(key);
            assertNotNull(value, key + " in " + locale);
            assertFalse(value.isBlank(), key + " in " + locale);
            assertEquals(placeholders(english.getProperty(key)), placeholders(value), key + " in " + locale);
        }
    }

    private static Properties bundle(String locale) throws IOException {
        final Properties bundle = new Properties();
        try (InputStream in = ZoneCommandTranslationsTest.class.getResourceAsStream("/translations/core_" + locale + ".properties")) {
            assertNotNull(in, locale);
            bundle.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return bundle;
    }

    private static Set<String> placeholders(String value) {
        final Set<String> found = new TreeSet<>();
        final Matcher matcher = PLACEHOLDER.matcher(value);
        while (matcher.find()) {
            found.add(matcher.group());
        }
        return found;
    }

    /** The translation keys in a message, in reading order, arguments left out. */
    private static List<String> keys(Component component) {
        assertNotNull(component);
        final List<String> keys = new ArrayList<>();
        if (component instanceof TranslatableComponent translatable) {
            keys.add(translatable.key());
        }
        for (Component child : component.children()) {
            keys.addAll(keys(child));
        }
        return keys;
    }
}
