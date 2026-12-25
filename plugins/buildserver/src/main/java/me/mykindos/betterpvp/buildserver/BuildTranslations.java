package me.mykindos.betterpvp.buildserver;

import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.translation.GlobalTranslator;
import net.kyori.adventure.translation.TranslationStore;

/** Has Paper show this plugin's messages in each player's language, or else in English. */
@UtilityClass
class BuildTranslations {

    private static final List<String> LANGUAGES = List.of("en", "ar", "de", "es", "fr", "ja", "ko", "ms", "nl", "pl", "ru", "zh");

    static void register() {
        final TranslationStore.StringBased<MessageFormat> store = TranslationStore.messageFormat(Key.key("betterpvp", "buildserver"));
        store.defaultLocale(Locale.ENGLISH);
        for (String language : LANGUAGES) {
            final Locale locale = Locale.forLanguageTag(language);
            store.registerAll(locale, ResourceBundle.getBundle("translations.buildserver", locale, BuildTranslations.class.getClassLoader()), false);
        }
        GlobalTranslator.translator().addSource(store);
    }
}
