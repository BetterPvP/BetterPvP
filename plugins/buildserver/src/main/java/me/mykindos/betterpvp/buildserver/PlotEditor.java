package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import me.mykindos.betterpvp.buildmod.protocol.ResizePlot;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** Makes plots for new structures, and changes how large plots are. Everyone in the world sees the change right away. */
@Singleton
class PlotEditor {

    private static final int NEW_SIZE = 16;
    /** Reading a plot takes memory for every block. */
    private static final int LARGEST = 128;

    private final StructureWorlds structures;
    private final StructureList list;

    @Inject
    PlotEditor(StructureWorlds structures, StructureList list) {
        this.structures = structures;
        this.list = list;
    }

    void create(Player player, String name, String groupName) {
        final World world = player.getWorld();
        final Optional<StructureSet> set = structures.find(world);
        final Optional<StructureSet.Group> group = set.stream().flatMap(found -> found.getGroups().stream())
                .filter(found -> found.getName().equals(groupName)).findAny();
        if (group.isEmpty()) {
            return;
        }
        final Optional<String> structure = group.get().structureOf(name);
        if (structure.isEmpty()) {
            refuse(player, "name");
            return;
        }
        final Plots plots = Plots.read(world);
        if (plots.find(structure.get()).isPresent()) {
            refuse(player, "taken", Component.text(StructureSet.titleOf(structure.get())));
            return;
        }
        plots.getPlots().add(plots.place(set.get(), new Plot(structure.get(), set.get().assetOf(structure.get()), 0, StructureWorlds.GROUND, 0,
                NEW_SIZE - 1, StructureWorlds.GROUND + NEW_SIZE - 1, NEW_SIZE - 1, null, null)));
        plots.write(world);
        list.showChanged(world, structure.get());
        list.enter(player, structure.get());
    }

    void resize(Player player, ResizePlot request) {
        final World world = player.getWorld();
        if (structures.find(world).isEmpty() || Math.abs((long) request.getAmount()) > LARGEST) {
            return;
        }
        final Plots plots = Plots.read(world);
        final Optional<Plot> old = plots.find(request.getId());
        if (old.isEmpty()) {
            return;
        }
        final Plot resized = old.get().grow(request.getSide(), request.getAmount());
        if (!hasGoodSize(resized, old.get(), world)) {
            refuse(player, "size", Component.text(LARGEST));
            return;
        }
        if (plots.getPlots().stream().anyMatch(other -> !other.equals(old.get()) && other.isNear(resized, 1))) {
            refuse(player, "near");
            return;
        }
        plots.getPlots().replaceAll(plot -> plot.equals(old.get()) ? resized : plot);
        plots.write(world);
        list.showChanged(world, resized.getStructure());
    }

    private static boolean hasGoodSize(Plot plot, Plot old, World world) {
        return isGood(plot.getMaxX() - plot.getMinX(), old.getMaxX() - old.getMinX())
                && isGood(plot.getMaxY() - plot.getMinY(), old.getMaxY() - old.getMinY())
                && isGood(plot.getMaxZ() - plot.getMinZ(), old.getMaxZ() - old.getMinZ())
                && plot.getMinY() >= world.getMinHeight() && plot.getMaxY() < world.getMaxHeight();
    }

    /** A published structure can be larger than plots get here, and still shrink. Both count from the first block to the last. */
    private static boolean isGood(int length, int before) {
        return length >= 0 && length < Math.max(LARGEST, before + 1);
    }

    private static void refuse(Player player, String reason, Component... words) {
        player.sendMessage(Component.translatable("buildserver.plot." + reason, NamedTextColor.RED, words));
    }
}
