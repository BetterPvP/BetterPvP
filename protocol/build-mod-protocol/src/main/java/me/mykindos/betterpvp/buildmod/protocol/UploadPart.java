package me.mykindos.betterpvp.buildmod.protocol;

import java.nio.ByteBuffer;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.Value;

/**
 * The next bytes of a file, sent on {@link #CHANNEL} as they are. They arrive in order. The proxies end a connection that
 * sends more than 5 MB a second, and one plugin message holds at most 32 KB.
 */
@Value
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class UploadPart {

    public static final String CHANNEL = "betterpvp:upload";
    public static final int MOST_BYTES = 30_000;
    /** How far the mod may be ahead of the last {@link UploadStatus}. This keeps the rest of the connection quick. */
    public static final long MOST_AHEAD = 16L * MOST_BYTES;

    /** The one in {@link StartUpload}. */
    int id;
    byte[] bytes;

    public static byte[] encode(int id, byte[] bytes) {
        return ByteBuffer.allocate(Integer.BYTES + bytes.length).putInt(id).put(bytes).array();
    }

    /** Empty when it is too short to be one. */
    public static Optional<UploadPart> decode(byte[] message) {
        if (message.length <= Integer.BYTES) {
            return Optional.empty();
        }
        final ByteBuffer buffer = ByteBuffer.wrap(message);
        final int id = buffer.getInt();
        final byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return Optional.of(new UploadPart(id, bytes));
    }
}
