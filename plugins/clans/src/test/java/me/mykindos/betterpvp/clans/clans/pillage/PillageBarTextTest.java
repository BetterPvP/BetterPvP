package me.mykindos.betterpvp.clans.clans.pillage;

import me.mykindos.betterpvp.core.components.clans.IClan;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The siege bars are translated for each viewer: their text comes from translation keys, with the clan and the time
 * left as arguments.
 */
class PillageBarTextTest {
    // Probe for the CI pipefail fix: this line does not compile. Never merge.
    private final int probe = "not an int";

    private static final List<String> KEYS = List.of("clans.pillage.bar.sieged", "clans.pillage.bar.sieging",
            "clans.pillage.bar.time");

    @Test
    void theBarsNameTheOtherClanAndTheTimeLeftThroughTranslationKeys() {
        final Pillage pillage = new Pillage(clan("Wolves"), clan("Bears"));
        final long now = System.currentTimeMillis();
        pillage.setPillageStartTime(now);
        // Four and a half minutes, with a little slack so a slow tick still reads 4m 29s or 4m 30s
        pillage.setPillageFinishTime(now + 270_500);
        pillage.setAbsolutionFinishTime(now + 270_500);

        pillage.updateBossBar();

        final TranslatableComponent sieged = translatable(pillage.getSiegedBar().name(), "clans.pillage.bar.sieged");
        assertEquals(NamedTextColor.GRAY, sieged.color());
        assertEquals("Wolves", text(sieged.arguments().get(0)));
        assertEquals(NamedTextColor.RED, sieged.arguments().get(0).asComponent().color());
        final TranslatableComponent time = translatable(sieged.arguments().get(1).asComponent(), "clans.pillage.bar.time");
        assertEquals("4", text(time.arguments().get(0)));
        assertTrue(List.of("29", "30").contains(text(time.arguments().get(1))));

        final TranslatableComponent sieging = translatable(pillage.getSiegingBar().name(), "clans.pillage.bar.sieging");
        assertEquals("Bears", text(sieging.arguments().get(0)));
        assertEquals(NamedTextColor.GREEN, sieging.arguments().get(0).asComponent().color());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    void everyLocaleHasTheBarText(String locale) throws IOException {
        final Properties bundle = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/translations/clans_" + locale + ".properties")) {
            assertNotNull(in, locale);
            bundle.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        for (String key : KEYS) {
            final String value = bundle.getProperty(key);
            assertNotNull(value, key + " in " + locale);
            assertTrue(value.contains("{0}") && value.contains("{1}"), key + " in " + locale + " names both arguments");
        }
    }

    private static TranslatableComponent translatable(Component component, String key) {
        final TranslatableComponent translatable = assertInstanceOf(TranslatableComponent.class, component);
        assertEquals(key, translatable.key());
        return translatable;
    }

    private static String text(TranslationArgument argument) {
        return assertInstanceOf(TextComponent.class, argument.asComponent()).content();
    }

    private static IClan clan(String name) {
        final IClan clan = mock(IClan.class);
        when(clan.getName()).thenReturn(name);
        return clan;
    }

}
