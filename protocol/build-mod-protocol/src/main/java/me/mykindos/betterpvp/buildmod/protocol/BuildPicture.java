package me.mykindos.betterpvp.buildmod.protocol;

import java.util.Base64;
import java.util.Optional;
import lombok.Value;

/**
 * What a build looks like. The mod sends one of the build that its player is in, and gets one in answer to
 * {@link FindPicture}.
 */
@Value
public class BuildPicture {

    public static final int WIDTH = 320;
    public static final int HEIGHT = 180;
    /** What fits in a plugin message to the server, which holds 32 KB, as text. */
    public static final int MOST_BYTES = 23_000;

    /** The name of the build. On the way to the server it is the key of the world that the picture shows. */
    String build;
    /** The same as in {@link BuildPage.Build}. */
    long taken;
    /** The bytes of a JPEG file, in base 64. */
    String jpeg;

    public static BuildPicture of(String build, long taken, byte[] jpeg) {
        return new BuildPicture(build, taken, Base64.getEncoder().encodeToString(jpeg));
    }

    /** Empty when it is too large or can't be a JPEG file. */
    public Optional<byte[]> bytes() {
        if (jpeg == null || jpeg.length() > (MOST_BYTES + 2) / 3 * 4) {
            return Optional.empty();
        }
        try {
            final byte[] bytes = Base64.getDecoder().decode(jpeg);
            return bytes.length > 3 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 ? Optional.of(bytes) : Optional.empty();
        } catch (IllegalArgumentException broken) {
            return Optional.empty();
        }
    }
}
