package me.mykindos.betterpvp.buildserver;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Value;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import org.bukkit.NamespacedKey;

/** A file someone uploaded. The store has it under {@link #entry}, which holds everything about it. */
@Value
class Upload {

    /** The namespace of the worlds. */
    static final String WORLDS = "upload";
    private static final int LONGEST_NAME = 32;
    private static final Pattern ENTRY = Pattern.compile("upload=([a-z]+)=(\\d{1,18})=(\\d{1,18})=(.+)");
    private static final Pattern EXTENSION = Pattern.compile("\\.[A-Za-z]+$");
    private static final Pattern NOT_IN_NAMES = Pattern.compile("[\\p{C}§/\\\\]");

    String kind;
    /** When it was uploaded, in milliseconds since 1970. */
    long time;
    long size;
    String name;

    String entry() {
        return "upload=" + kind + "=" + time + "=" + size + "=" + BuildNames.encode(name);
    }

    static Optional<Upload> of(String entry) {
        final Matcher parts = ENTRY.matcher(entry);
        return parts.matches()
                ? Optional.of(new Upload(parts.group(1), Long.parseLong(parts.group(2)), Long.parseLong(parts.group(3)), BuildNames.decode(parts.group(4))))
                : Optional.empty();
    }

    /** What a file is called in the list. A build can have the same name. */
    static String nameOf(String file) {
        final String name = NOT_IN_NAMES.matcher(EXTENSION.matcher(file).replaceFirst("")).replaceAll("").strip();
        final String cut = name.substring(0, name.offsetByCodePoints(0, Math.min(name.codePointCount(0, name.length()), LONGEST_NAME)));
        final String fitting = cut.length() <= LONGEST_NAME ? cut : cut.substring(0, LONGEST_NAME);
        return BuildNames.isName(fitting) ? fitting : "upload";
    }

    boolean isWorld() {
        return kind.equals(Uploads.Upload.WORLD);
    }

    /** The world people visit it in. */
    NamespacedKey toWorld() {
        return new NamespacedKey(WORLDS, time + "-" + BuildNames.encode(name));
    }

    Uploads.Upload toMessage() {
        return new Uploads.Upload(entry(), name, kind, size);
    }
}
