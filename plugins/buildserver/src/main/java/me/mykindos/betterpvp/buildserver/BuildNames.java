package me.mykindos.betterpvp.buildserver;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.bukkit.NamespacedKey;
import org.bukkit.World;

/**
 * What builds are called. Worlds and the store only take plain lowercase characters, so there any other one is written
 * as a dot and its code.
 */
@UtilityClass
class BuildNames {

    static final String NAMESPACE = "build";
    private static final String ENTRY = "build=";
    private static final int LONGEST = 32;
    /** No control characters, and no {@code §}, which styles the text after it. */
    private static final Pattern NAME = Pattern.compile("[^\\p{C}§]+");
    private static final Pattern NOT_PLAIN = Pattern.compile("[^a-z0-9_-]");
    private static final Pattern CODE = Pattern.compile("\\.([0-9a-f]{4})");

    static boolean isName(String name) {
        return name.length() <= LONGEST && name.equals(name.strip()) && NAME.matcher(name).matches();
    }

    static NamespacedKey world(String name) {
        return new NamespacedKey(NAMESPACE, encode(name));
    }

    static String entry(String name) {
        return ENTRY + encode(name);
    }

    /** The name of the build a world belongs to. */
    static Optional<String> of(World world) {
        return Optional.of(world.getKey()).filter(key -> key.getNamespace().equals(NAMESPACE)).map(key -> decode(key.getKey()));
    }

    /** The name of the build an entry of the store belongs to. */
    static Optional<String> of(String entry) {
        return entry.startsWith(ENTRY) ? Optional.of(decode(entry.substring(ENTRY.length()))) : Optional.empty();
    }

    static String encode(String name) {
        return NOT_PLAIN.matcher(name).replaceAll(other -> other.group().chars()
                .mapToObj(".%04x"::formatted)
                .collect(Collectors.joining()));
    }

    /** For the asset store, which takes no dots. Two names never get the same one. */
    static String plain(String name) {
        return "build-" + encode(name).replace("-", "--").replace('.', '-');
    }

    static String decode(String plain) {
        return CODE.matcher(plain).replaceAll(code -> Matcher.quoteReplacement(
                String.valueOf((char) Integer.parseInt(code.group(1), 16))));
    }
}
