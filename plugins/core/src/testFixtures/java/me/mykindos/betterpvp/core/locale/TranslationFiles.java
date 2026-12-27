package me.mykindos.betterpvp.core.locale;

import lombok.experimental.UtilityClass;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Finds lines of a translation file that look right but reach the player broken.
 */
@UtilityClass
public class TranslationFiles {

    /** Java drops the spaces a value starts with unless the first is escaped, as in {@code key=\ text}. */
    private static final Pattern DROPPED_SPACE = Pattern.compile("[^#!=\\s]+=\\s+\\S.*");

    /** A single apostrophe disappears and leaves every placeholder after it as a raw {0}. It has to be doubled. */
    private static final Pattern LONE_APOSTROPHE = Pattern.compile("[^#!=\\s]+=(.*[^'])?'([^'].*)?");

    public static List<String> brokenLines(String module, String locale) throws IOException {
        final String file = "/translations/" + module + "_" + locale + ".properties";
        try (InputStream in = TranslationFiles.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IOException("No " + file);
            }
            return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines()
                    .filter(line -> DROPPED_SPACE.matcher(line).matches() || LONE_APOSTROPHE.matcher(line).matches())
                    .toList();
        }
    }
}
