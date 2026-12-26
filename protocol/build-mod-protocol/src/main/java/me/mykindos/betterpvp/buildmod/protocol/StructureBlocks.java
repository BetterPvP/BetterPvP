package me.mykindos.betterpvp.buildmod.protocol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import lombok.Value;

/** What a structure is built of, so that the mod can draw it where it isn't. */
@Value
public class StructureBlocks {

    /** The most blocks a structure can span, air included. */
    public static final int LARGEST = 1 << 24;

    String structure;
    int width;
    int height;
    int length;
    /** The block that lands on the datapoint, counted from the lowest corner. */
    int anchorX;
    int anchorY;
    int anchorZ;
    /** Which way its builder faced. It is turned from there to the way the datapoint faces. */
    float yaw;
    /** The blocks it has, as commands write them. */
    List<String> palette;
    /** Two bytes for each block: 0 for air, or its place in the palette counted from 1. By x, then z, then y. Compressed. */
    String blocks;

    public static String pack(short[] blocks) {
        final ByteBuffer bytes = ByteBuffer.allocate(blocks.length * Short.BYTES);
        bytes.asShortBuffer().put(blocks);
        final ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(packed)) {
            deflater.write(bytes.array());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Base64.getEncoder().encodeToString(packed.toByteArray());
    }

    /** Empty when it doesn't fit the size, since any server can send one. */
    public Optional<short[]> unpack() {
        if (blocks == null || palette == null || width < 1 || height < 1 || length < 1 || (long) width * height > LARGEST || (long) width * height * length > LARGEST) {
            return Optional.empty();
        }
        final short[] unpacked = new short[width * height * length];
        final int size = unpacked.length * Short.BYTES;
        try (InflaterInputStream inflater = new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(blocks)))) {
            final byte[] bytes = inflater.readNBytes(size);
            if (bytes.length != size) {
                return Optional.empty();
            }
            ByteBuffer.wrap(bytes).asShortBuffer().get(unpacked);
            return Optional.of(unpacked);
        } catch (IOException | IllegalArgumentException broken) {
            return Optional.empty();
        }
    }
}
