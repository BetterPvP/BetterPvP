package me.mykindos.betterpvp.buildserver;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.TreeSet;
import lombok.Value;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import me.mykindos.betterpvp.structure.CapturedRegion;
import me.mykindos.betterpvp.structure.Schematic;

/** What stands on a plot, as it would be published. */
@Value
class PlotContent {

    Schematic schematic;
    boolean anchored;
    /** Two plots with the same one hold the same blocks and datapoints. */
    String hash;

    static PlotContent of(Schematic schematic, boolean anchored) {
        return new PlotContent(schematic, anchored, hash(schematic));
    }

    /** What the mod's list says about a structure that was published with the hash of its plot. */
    String stateOn(Plot plot) {
        if (!anchored) {
            return Structures.Structure.NO_ANCHOR;
        }
        if (plot.getPublished() == null) {
            return Structures.Structure.NEW;
        }
        return hash.equals(plot.getPublished()) ? Structures.Structure.PUBLISHED : Structures.Structure.CHANGED;
    }

    private static String hash(Schematic schematic) {
        final MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        digest.update(ByteBuffer.allocate(28).putInt(schematic.getWidth()).putInt(schematic.getHeight()).putInt(schematic.getLength())
                .putInt(schematic.getAnchorX()).putInt(schematic.getAnchorY()).putInt(schematic.getAnchorZ()).putFloat(schematic.getAnchorYaw()).flip());
        // Always in the same order
        for (Schematic.PlacedBlock block : schematic.getBlocks()) {
            digest.update(block.getData().getAsString().getBytes(StandardCharsets.UTF_8));
            if (block.getLooks() != null) {
                digest.update(block.getLooks());
            }
            digest.update((byte) 0);
        }
        // Their order in the world says nothing
        schematic.getRegions().stream().map(PlotContent::describe).sorted()
                .forEach(datapoint -> digest.update(datapoint.getBytes(StandardCharsets.UTF_8)));
        return HexFormat.of().formatHex(digest.digest());
    }

    private static String describe(CapturedRegion datapoint) {
        return datapoint.getName() + datapoint.getType() + new TreeSet<>(datapoint.getTags()) + datapoint.getPoints();
    }
}
