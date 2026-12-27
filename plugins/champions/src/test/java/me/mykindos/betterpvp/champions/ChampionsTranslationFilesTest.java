package me.mykindos.betterpvp.champions;

import me.mykindos.betterpvp.core.locale.TranslationFiles;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChampionsTranslationFilesTest {

    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    void leadingSpacesAreEscapedAndApostrophesDoubled(String locale) throws IOException {
        assertEquals(List.of(), TranslationFiles.brokenLines("champions", locale));
    }
}
