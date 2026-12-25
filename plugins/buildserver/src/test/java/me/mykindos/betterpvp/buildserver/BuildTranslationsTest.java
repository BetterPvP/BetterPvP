package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.translation.GlobalTranslator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The build server's messages")
class BuildTranslationsTest {

    private static String render(String key, String language) {
        final Component message = GlobalTranslator.render(Component.translatable(key, Component.text("castle")), Locale.forLanguageTag(language));
        return Stream.concat(Stream.of(message), message.children().stream()).map(part -> ((TextComponent) part).content()).collect(Collectors.joining());
    }

    @Test
    @DisplayName("exist in every language and name the build")
    void everyLanguage() {
        BuildTranslations.register();
        for (String key : List.of("opening", "missing", "taken", "bad-name", "failed")) {
            final long distinct = Stream.of("en", "ar", "de", "es", "fr", "ja", "ko", "ms", "nl", "pl", "ru", "zh")
                    .map(language -> render("buildserver.build." + key, language))
                    .filter(text -> text.contains("castle"))
                    .distinct().count();
            assertEquals(12, distinct, key);
        }
        final long lists = Stream.of("en", "ar", "de", "es", "fr", "ja", "ko", "ms", "nl", "pl", "ru", "zh")
                .map(language -> render("buildserver.build.list-failed", language))
                .filter(text -> !text.contains("\uFFFD"))
                .distinct().count();
        assertEquals(12, lists, "list-failed");
        assertEquals("Impossible d'ouvrir castle. Réessayez dans un instant", render("buildserver.build.failed", "fr"));
    }
}
