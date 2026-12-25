package me.mykindos.betterpvp.buildserver;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import me.mykindos.betterpvp.structure.CapturedRegionCodec;
import me.mykindos.betterpvp.structure.Schematic;
import me.mykindos.betterpvp.structure.SchematicFormat;
import org.bukkit.Bukkit;

/** Structures as text, since WorldEdit needs a real server: the size and anchor, a line for each block, then the datapoints. */
class TextFormat implements SchematicFormat {

    private static final String DATAPOINTS = "datapoints";

    @Override
    public String id() {
        return "text";
    }

    @Override
    public Set<String> extensions() {
        return Set.of("structure");
    }

    @Override
    public Schematic read(InputStream in) throws IOException {
        final List<String> lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        final String[] size = lines.getFirst().split(" ");
        final int end = lines.indexOf(DATAPOINTS);
        final List<Schematic.PlacedBlock> blocks = new ArrayList<>();
        for (String line : lines.subList(1, end)) {
            final String[] block = line.split(" ");
            blocks.add(new Schematic.PlacedBlock(Integer.parseInt(block[0]), Integer.parseInt(block[1]), Integer.parseInt(block[2]), Bukkit.createBlockData(block[3])));
        }
        final CapturedRegionCodec.Document document = CapturedRegionCodec.read(new ByteArrayInputStream(lines.get(end + 1).getBytes(StandardCharsets.UTF_8)));
        return new Schematic(Integer.parseInt(size[0]), Integer.parseInt(size[1]), Integer.parseInt(size[2]),
                Integer.parseInt(size[3]), Integer.parseInt(size[4]), Integer.parseInt(size[5]), blocks, document.getRegions(), document.getAnchorYaw());
    }

    @Override
    public void write(OutputStream out, Schematic schematic) throws IOException {
        final StringBuilder text = new StringBuilder("%d %d %d %d %d %d\n".formatted(schematic.getWidth(), schematic.getHeight(), schematic.getLength(),
                schematic.getAnchorX(), schematic.getAnchorY(), schematic.getAnchorZ()));
        for (Schematic.PlacedBlock block : schematic.getBlocks()) {
            text.append("%d %d %d %s\n".formatted(block.getX(), block.getY(), block.getZ(), block.getData().getAsString()));
        }
        final ByteArrayOutputStream datapoints = new ByteArrayOutputStream();
        CapturedRegionCodec.write(datapoints, schematic.getRegions(), schematic.getAnchorYaw());
        out.write((text + DATAPOINTS + "\n" + datapoints.toString(StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8));
    }
}
