package me.mykindos.betterpvp.buildserver;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.function.Consumer;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagTypes;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;

/**
 * 32 by 32 chunks of a world. The file starts with where each chunk is, in sectors of 4096 bytes, and when it was
 * saved. A chunk starts with its length and how it is packed.
 */
@RequiredArgsConstructor
class RegionFile {

    private static final int SECTOR = 4096;
    private static final int CHUNKS = 1024;
    private static final int MOST_SECTORS = 255;
    private static final int GZIP = 1;
    private static final int ZLIB = 2;
    private static final int UNPACKED = 3;
    /** A chunk that is too large for this file is in one of its own. */
    private static final int ELSEWHERE = 128;
    private static final int MOST_PACKED = 16 * 1024 * 1024;

    private final int x;
    private final int z;
    private final int newestVersion;
    private final LargeChunks largeChunks;

    /** Reads every chunk, and writes them without their commands. */
    void clean(Path from, Path to) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(from.toFile(), "r"); RandomAccessFile out = new RandomAccessFile(to.toFile(), "rw")) {
            final BitSet used = new BitSet();
            int sector = 2;
            for (int chunk = 0; chunk < CHUNKS; chunk++) {
                in.seek(chunk * 4L);
                final int start = in.readInt() >>> 8;
                if (start == 0) {
                    continue;
                }
                in.seek(SECTOR + chunk * 4L);
                final int saved = in.readInt();
                in.seek((long) start * SECTOR);
                byte[] packed = pack(clean(read(in, nameOf(chunk))));
                // Many chunks in the same place would fill the disk
                final int end = (int) ((in.getFilePointer() + SECTOR - 1) / SECTOR);
                if (used.get(start, end).cardinality() > 0) {
                    throw new UploadRefusedException("broken");
                }
                used.set(start, end);
                int packing = ZLIB;
                if (packed.length + 5 > MOST_SECTORS * SECTOR) {
                    Files.write(to.resolveSibling(nameOf(chunk)), packed);
                    packed = new byte[0];
                    packing |= ELSEWHERE;
                }
                final int sectors = (packed.length + 5 + SECTOR - 1) / SECTOR;
                out.seek(chunk * 4L);
                out.writeInt(sector << 8 | sectors);
                out.seek(SECTOR + chunk * 4L);
                out.writeInt(saved);
                out.seek((long) sector * SECTOR);
                out.writeInt(packed.length + 1);
                out.writeByte(packing);
                out.write(packed);
                sector += sectors;
                out.setLength((long) sector * SECTOR);
            }
        } catch (EOFException e) {
            throw new UploadRefusedException("broken");
        }
    }

    /** Reads every chunk. */
    void read(Path from, Consumer<CompoundBinaryTag> use) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(from.toFile(), "r")) {
            for (int chunk = 0; chunk < CHUNKS && in.length() > 0; chunk++) {
                in.seek(chunk * 4L);
                final int start = in.readInt() >>> 8;
                if (start > 0) {
                    in.seek((long) start * SECTOR);
                    use.accept(read(in, nameOf(chunk)));
                }
            }
        }
    }

    private String nameOf(int chunk) {
        return "c." + (x * 32 + chunk % 32) + "." + (z * 32 + chunk / 32) + ".mcc";
    }

    private CompoundBinaryTag read(RandomAccessFile in, String name) throws IOException {
        final int length = in.readInt() - 1;
        final int packing = in.readUnsignedByte();
        if (length < 0 || length > MOST_PACKED) {
            throw new UploadRefusedException("broken");
        }
        final byte[] packed;
        if ((packing & ELSEWHERE) == 0) {
            packed = new byte[length];
            in.readFully(packed);
        } else {
            packed = largeChunks.read(name, MOST_PACKED);
        }
        return BoundedNbt.read(() -> {
            final InputStream bytes = new ByteArrayInputStream(packed);
            return switch (packing & ~ELSEWHERE) {
                case GZIP -> new GZIPInputStream(bytes);
                case ZLIB -> new InflaterInputStream(bytes);
                case UNPACKED -> bytes;
                default -> throw new IOException("There is no packing " + packing);
            };
        });
    }

    private CompoundBinaryTag clean(CompoundBinaryTag chunk) throws UploadRefusedException {
        if (chunk.getInt("DataVersion") > newestVersion) {
            throw new UploadRefusedException("newer");
        }
        final CompoundBinaryTag cleaned = CommandCleaner.clean(chunk);
        final CompoundBinaryTag level = cleaned.getCompound("Level");
        // From before Minecraft 1.13
        return level.contains("Sections", BinaryTagTypes.LIST)
                ? cleaned.put("Level", level.put("Sections", ListBinaryTag.from(level.getList("Sections").stream().map(RegionFile::cleanSection).toList())))
                : cleaned;
    }

    private static BinaryTag cleanSection(BinaryTag tag) {
        return tag instanceof CompoundBinaryTag section && section.contains("Blocks", BinaryTagTypes.BYTE_ARRAY)
                ? section.putByteArray("Blocks", CommandCleaner.withoutNumbers(section.getByteArray("Blocks")))
                : tag;
    }

    private static byte[] pack(CompoundBinaryTag chunk) throws IOException {
        final ByteArrayOutputStream packed = new ByteArrayOutputStream();
        final Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try (DeflaterOutputStream out = new DeflaterOutputStream(packed, deflater)) {
            BinaryTagIO.writer().write(chunk, out);
        } finally {
            deflater.end();
        }
        return packed.toByteArray();
    }

    /** Reads the file of a chunk that is not in the region's own. */
    interface LargeChunks {
        byte[] read(String name, int mostBytes) throws IOException;
    }
}
