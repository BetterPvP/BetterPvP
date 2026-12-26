package me.mykindos.betterpvp.buildmod.protocol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import lombok.Value;

/** Where the bones of a model are while it plays an animation over and over. */
@Value
public class ModelMotion {

    /** A place in blocks, a turn as a quaternion and a size, each along X, Y and Z. */
    public static final int NUMBERS = 10;
    private static final int MOST_NUMBERS = 1 << 22;

    String model;
    /** As it was asked for. */
    String animation;
    /** How long it takes, until it starts again. */
    float seconds;
    /** How many moments there are, all equally far apart. 1 for a model that stands still. */
    int moments;
    /** The names of its bones in the resource pack. */
    List<String> bones;
    /** Two bytes for each number. By bone, then number, then moment, which puts what stays the same together. Compressed. */
    String places;

    /** @param numbers by bone, then number, then moment */
    public static String pack(float[] numbers) {
        final ByteBuffer bytes = ByteBuffer.allocate(numbers.length * Short.BYTES);
        for (float number : numbers) {
            bytes.putShort(Float.floatToFloat16(number));
        }
        final ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(packed, new Deflater(Deflater.BEST_COMPRESSION))) {
            deflater.write(bytes.array());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Base64.getEncoder().encodeToString(packed.toByteArray());
    }

    /** Empty when it doesn't fit the bones and moments, since any server can send one. */
    public Optional<float[]> unpack() {
        if (places == null || bones == null || moments < 1 || !(seconds >= 0) || (long) bones.size() * NUMBERS * moments > MOST_NUMBERS) {
            return Optional.empty();
        }
        final float[] numbers = new float[bones.size() * NUMBERS * moments];
        try (InflaterInputStream inflater = new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(places)))) {
            final byte[] bytes = inflater.readNBytes(numbers.length * Short.BYTES);
            if (bytes.length != numbers.length * Short.BYTES) {
                return Optional.empty();
            }
            final ShortBuffer halves = ByteBuffer.wrap(bytes).asShortBuffer();
            for (int index = 0; index < numbers.length; index++) {
                numbers[index] = Float.float16ToFloat(halves.get(index));
            }
            return Optional.of(numbers);
        } catch (IOException | IllegalArgumentException broken) {
            return Optional.empty();
        }
    }
}
