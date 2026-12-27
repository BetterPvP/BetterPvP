package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.core.locale.TranslationFiles;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClansTranslationFilesTest {

    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    void leadingSpacesAreEscapedAndApostrophesDoubled(String locale) throws IOException {
        assertEquals(List.of(), TranslationFiles.brokenLines("clans", locale));
    }
}
