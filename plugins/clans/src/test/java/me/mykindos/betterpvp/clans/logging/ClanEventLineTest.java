package me.mykindos.betterpvp.clans.logging;

import me.mykindos.betterpvp.clans.clans.repository.ClanEventRecord;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ClanEventLineTest {

    private static final List<String> LOCALES = List.of("en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja",
            "ko", "ms");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\d}");
    private static final Pattern LONE_APOSTROPHE = Pattern.compile("(?<!')'(?!')");

    @Test
    void everyEventHasALineInEveryLocaleWithTheSamePlaceholders() throws IOException {
        final List<String> keys = new ArrayList<>(Arrays.stream(ClanEventType.values())
                .map(type -> ClanEventLine.key(type.name())).toList());
        keys.addAll(List.of("clans.log.core-removed", "clans.log.disbanded", "clans.menu.clan-log.title"));
        final Properties english = load("en");
        for (String locale : LOCALES) {
            final Properties properties = load(locale);
            for (String key : keys) {
                final String value = properties.getProperty(key);
                assertNotNull(value, key + " is missing in " + locale);
                assertFalse(value.contains("<"), key + " has a tag in " + locale);
                assertFalse(LONE_APOSTROPHE.matcher(value).find(), key + " has a lone apostrophe in " + locale);
                assertEquals(placeholders(english.getProperty(key)), placeholders(value), key + " in " + locale);
            }
        }
    }

    @Test
    void aTypeIsWordedByItsOwnKey() {
        assertEquals("clans.log.alliance-request", ClanEventLine.key("ALLIANCE_REQUEST"));
        assertEquals("clans.log.create", ClanEventLine.key("CREATE"));
    }

    @Test
    void anEventNamesWhoDidItToWhomAndInWhichClan() {
        final TranslatableComponent line = translatable(event("KICK", "Steve", "Alex", null, null, null));
        assertEquals("clans.log.kick", line.key());
        assertEquals(List.of("Steve", "Alex", "Wolves", "?", ""),
                line.arguments().stream().map(argument -> plain(argument.asComponent())).toList());

        final TranslatableComponent promoted = translatable(event("PROMOTE", "Steve", "Alex", "MEMBER", null, null));
        final TranslatableComponent rank = assertInstanceOf(TranslatableComponent.class,
                promoted.arguments().get(4).asComponent());
        assertEquals("clans.camp.rank.member", rank.key());

        assertEquals("world/ 1/ 2", plain(translatable(event("CLAIM", "Steve", null, null, "world/ 1/ 2", null))
                .arguments().get(4).asComponent()));
    }

    @Test
    void aCoreWithNoPlaceWasRemovedAndAClanNoOneDisbandedRanOut() {
        assertEquals("clans.log.core-removed", translatable(event("SETCORE", "Steve", null, null, null, null)).key());
        assertEquals("clans.log.setcore",
                translatable(event("SETCORE", "Steve", null, null, null, "world, 1, 2, 3")).key());
        assertEquals("clans.log.disbanded", translatable(event("DISBAND", null, null, null, null, null)).key());
        assertEquals("clans.log.disband", translatable(event("DISBAND", "Steve", null, null, null, null)).key());
    }

    @Test
    void aCopiedLogShowsItsEnglishLineAsItWas() {
        final ClanEventRecord copied = new ClanEventRecord(1, "JOIN", 0, "Steve", null, "Wolves", null, null, null,
                null, "Steve (uuid) joined Wolves (1)");
        assertEquals("Steve (uuid) joined Wolves (1)", plain(ClanEventLine.line(copied)));
    }

    private static ClanEventRecord event(String type, String actor, String target, String rank, String chunk,
                                         String location) {
        return new ClanEventRecord(1, type, 0, actor, target, "Wolves", null, rank, chunk, location, null);
    }

    private static TranslatableComponent translatable(ClanEventRecord event) {
        return assertInstanceOf(TranslatableComponent.class, ClanEventLine.line(event));
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static Set<String> placeholders(String value) {
        final Matcher matcher = PLACEHOLDER.matcher(value);
        return matcher.results().map(result -> result.group()).collect(Collectors.toSet());
    }

    private Properties load(String locale) throws IOException {
        final Properties properties = new Properties();
        try (InputStream in = Objects.requireNonNull(
                getClass().getResourceAsStream("/translations/clans_" + locale + ".properties"), locale)) {
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
