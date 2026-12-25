package me.mykindos.betterpvp.buildserver;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;

/** Makes small worlds the way the game writes them. */
final class Worlds {

    static final int SECTOR = 4096;

    private Worlds() {
    }

    static byte[] zip(Map<String, byte[]> files) {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        // As older Windows programs do
        try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.ISO_8859_1)) {
            for (Map.Entry<String, byte[]> file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** What a level.dat holds under Data. */
    static CompoundBinaryTag readLevel(Path file) throws IOException {
        try (InputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            return BinaryTagIO.reader().read(in).getCompound("Data");
        }
    }

    static byte[] level(int version) {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(bytes)) {
            BinaryTagIO.writer().write(CompoundBinaryTag.builder().put("Data", CompoundBinaryTag.builder().putInt("DataVersion", version)
                    .putInt("SpawnX", 8).putInt("SpawnY", 70).putInt("SpawnZ", -3).build()).build(), out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** One with a command block among its blocks, and one more with its data. */
    static CompoundBinaryTag chunk(int version) {
        return CompoundBinaryTag.builder().putInt("DataVersion", version)
                .put("sections", ListBinaryTag.from(List.of(CompoundBinaryTag.builder().put("block_states", CompoundBinaryTag.builder()
                        .put("palette", ListBinaryTag.from(List.of(
                                CompoundBinaryTag.builder().putString("Name", "minecraft:stone").build(),
                                CompoundBinaryTag.builder().putString("Name", "minecraft:command_block").build()))).build()).build())))
                .put("block_entities", ListBinaryTag.from(List.of(
                        CompoundBinaryTag.builder().putString("id", "minecraft:command_block").putString("Command", "op Mira").build(),
                        CompoundBinaryTag.builder().putString("id", "minecraft:chest").build())))
                .build();
    }

    static byte[] pack(CompoundBinaryTag chunk) {
        final ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (DeflaterOutputStream out = new DeflaterOutputStream(packed)) {
            BinaryTagIO.writer().write(chunk, out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return packed.toByteArray();
    }

    /** A region with one chunk, at the given place in it. */
    static byte[] region(int index, int packing, byte[] packed) {
        final int sectors = (packed.length + 5 + SECTOR - 1) / SECTOR;
        return ByteBuffer.allocate((2 + sectors) * SECTOR)
                .putInt(index * 4, 2 << 8 | sectors)
                .putInt(SECTOR + index * 4, 1234)
                .position(2 * SECTOR).putInt(packed.length + 1).put((byte) packing).put(packed).array();
    }
}
