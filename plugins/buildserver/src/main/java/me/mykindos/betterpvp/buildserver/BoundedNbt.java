package me.mykindos.betterpvp.buildserver;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.CompoundBinaryTag;

/**
 * Reads the game's data from a file nobody vouches for. Once read, a tag of two bytes takes a hundred times that in memory,
 * so the tags are counted before any of them is read.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
class BoundedNbt {

    /** Unpacked. Around a hundred million blocks. */
    private static final long MOST_BYTES = 128L * 1024 * 1024;
    private static final int MOST_TAGS = 2_000_000;
    private static final int DEEPEST = 512;

    private static final int END = 0;
    private static final int LIST = 9;
    private static final int COMPOUND = 10;

    private final DataInputStream in;
    private int tags;

    /** Opens the data twice. It has to be unpacked. */
    static CompoundBinaryTag read(Source source) throws UploadRefusedException {
        try {
            try (InputStream unpacked = source.open()) {
                new BoundedNbt(new DataInputStream(new BufferedInputStream(unpacked))).count();
            }
            // Its readNamed ignores the limit
            try (InputStream unpacked = source.open()) {
                return BinaryTagIO.reader(MOST_BYTES).read(unpacked);
            }
        } catch (IOException | RuntimeException e) {
            throw new UploadRefusedException("broken");
        }
    }

    private void count() throws IOException {
        final int type = in.readUnsignedByte();
        in.skipNBytes(in.readUnsignedShort());
        count(type, 0);
    }

    private void count(int type, int depth) throws IOException {
        if (++tags > MOST_TAGS || depth > DEEPEST) {
            throw new IOException("Too many tags");
        }
        switch (type) {
            case 1 -> in.skipNBytes(Byte.BYTES);
            case 2 -> in.skipNBytes(Short.BYTES);
            case 3, 5 -> in.skipNBytes(Integer.BYTES);
            case 4, 6 -> in.skipNBytes(Long.BYTES);
            case 7 -> skipArray(Byte.BYTES);
            case 8 -> in.skipNBytes(in.readUnsignedShort());
            case LIST -> {
                final int elements = in.readUnsignedByte();
                final int size = in.readInt();
                for (int i = 0; i < size; i++) {
                    count(elements, depth + 1);
                }
            }
            case COMPOUND -> {
                for (int next = in.readUnsignedByte(); next != END; next = in.readUnsignedByte()) {
                    in.skipNBytes(in.readUnsignedShort());
                    count(next, depth + 1);
                }
            }
            case 11 -> skipArray(Integer.BYTES);
            case 12 -> skipArray(Long.BYTES);
            default -> throw new IOException("There is no tag of type " + type);
        }
    }

    private void skipArray(int elementBytes) throws IOException {
        final long bytes = (long) in.readInt() * elementBytes;
        if (bytes < 0 || bytes > MOST_BYTES) {
            throw new IOException("An array of " + bytes + " bytes");
        }
        in.skipNBytes(bytes);
    }

    interface Source {
        InputStream open() throws IOException;
    }
}
