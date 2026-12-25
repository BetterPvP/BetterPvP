package me.mykindos.betterpvp.buildserver;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagTypes;
import net.kyori.adventure.nbt.CompoundBinaryTag;

/** An uploaded schematic, read in full so that a broken one never gets to WorldEdit, and without its commands. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
class SchematicFile {

    private static final int MOST_STATES = 1_000_000;
    private static final int MISSING = -1;
    private static final String AIR = "minecraft:air";
    private static final String ROOT = "Schematic";

    private final Map.Entry<String, CompoundBinaryTag> content;

    void write(Path file) throws IOException {
        BinaryTagIO.writer().writeNamed(content, file, BinaryTagIO.Compression.GZIP);
    }

    static SchematicFile read(Path upload, int newestVersion) throws UploadRefusedException {
        final CompoundBinaryTag file = BoundedNbt.read(upload);
        // The newest format has an unnamed tag around it
        final boolean wrapped = file.contains(ROOT, BinaryTagTypes.COMPOUND);
        final CompoundBinaryTag schematic = wrapped ? file.getCompound(ROOT) : file;
        if (schematic.getInt("DataVersion") > newestVersion) {
            throw new UploadRefusedException("newer");
        }
        final CompoundBinaryTag clean = CommandCleaner.clean(withoutCommandBlocks(schematic));
        return new SchematicFile(wrapped ? Map.entry("", CompoundBinaryTag.builder().put(ROOT, clean).build()) : Map.entry(ROOT, clean));
    }

    private static CompoundBinaryTag withoutCommandBlocks(CompoundBinaryTag schematic) throws UploadRefusedException {
        final long volume = (long) side(schematic, "Width") * side(schematic, "Height") * side(schematic, "Length");
        if (schematic.contains("Blocks", BinaryTagTypes.BYTE_ARRAY)) {
            return schematic.putByteArray("Blocks", withoutNumbers(schematic.getByteArray("Blocks"), volume));
        }
        if (schematic.contains("Blocks", BinaryTagTypes.COMPOUND)) {
            return schematic.put("Blocks", withoutStates(schematic.getCompound("Blocks"), "Data", volume));
        }
        return withoutStates(schematic, "BlockData", volume);
    }

    private static int side(CompoundBinaryTag schematic, String name) {
        return Short.toUnsignedInt(schematic.getShort(name));
    }

    /** From before Minecraft 1.13, when blocks were numbers. */
    private static byte[] withoutNumbers(byte[] blocks, long volume) throws UploadRefusedException {
        if (blocks.length != volume) {
            throw new UploadRefusedException("broken");
        }
        for (int i = 0; i < blocks.length; i++) {
            switch (Byte.toUnsignedInt(blocks[i])) {
                case 137, 210, 211 -> blocks[i] = 0;
                default -> { }
            }
        }
        return blocks;
    }

    /** The palette gives each block state a number, and the data lists those numbers. */
    private static CompoundBinaryTag withoutStates(CompoundBinaryTag blocks, String data, long volume) throws UploadRefusedException {
        if (!blocks.contains("Palette", BinaryTagTypes.COMPOUND) || !blocks.contains(data, BinaryTagTypes.BYTE_ARRAY)) {
            throw new UploadRefusedException("unknown");
        }
        final CompoundBinaryTag palette = blocks.getCompound("Palette");
        final int highest = palette.keySet().stream().mapToInt(palette::getInt).max().orElse(0);
        if (highest >= MOST_STATES || palette.keySet().stream().anyMatch(state -> palette.getInt(state) < 0)) {
            throw new UploadRefusedException("broken");
        }
        // WorldEdit wants the numbers without gaps
        final Map<String, Integer> states = new LinkedHashMap<>(Map.of(AIR, 0));
        final int[] numbers = new int[highest + 1];
        Arrays.fill(numbers, MISSING);
        for (String state : palette.keySet()) {
            final String kept = CommandCleaner.isCommand(state) ? AIR : state;
            states.putIfAbsent(kept, states.size());
            numbers[palette.getInt(state)] = states.get(kept);
        }
        final CompoundBinaryTag.Builder renumbered = CompoundBinaryTag.builder();
        states.forEach(renumbered::putInt);
        final CompoundBinaryTag cleaned = blocks.put("Palette", renumbered.build())
                .putByteArray(data, renumber(blocks.getByteArray(data), numbers, volume));
        // Only in the first version of the format, which checks it
        return blocks.contains("PaletteMax") ? cleaned.putInt("PaletteMax", states.size()) : cleaned;
    }

    /** Each number takes one to five bytes, of which all but the last have their highest bit set. */
    private static byte[] renumber(byte[] data, int[] numbers, long volume) throws UploadRefusedException {
        final ByteArrayOutputStream renumbered = new ByteArrayOutputStream(data.length);
        long blocks = 0;
        int number = 0;
        int shift = 0;
        for (byte part : data) {
            number |= (part & 0x7F) << shift;
            shift += 7;
            if (part >= 0) {
                if (number < 0 || number >= numbers.length || numbers[number] == MISSING) {
                    throw new UploadRefusedException("broken");
                }
                write(numbers[number], renumbered);
                blocks++;
                number = 0;
                shift = 0;
            } else if (shift > 28) {
                throw new UploadRefusedException("broken");
            }
        }
        if (blocks != volume || shift != 0) {
            throw new UploadRefusedException("broken");
        }
        return renumbered.toByteArray();
    }

    private static void write(int number, ByteArrayOutputStream out) {
        int left = number;
        while (left > 0x7F) {
            out.write(left & 0x7F | 0x80);
            left >>>= 7;
        }
        out.write(left);
    }
}
