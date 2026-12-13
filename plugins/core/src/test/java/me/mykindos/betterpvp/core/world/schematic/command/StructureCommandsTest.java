package me.mykindos.betterpvp.core.world.schematic.command;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.world.construction.ComponentKeys;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.TestStructureType;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.schematic.BlockBatchStore;
import me.mykindos.betterpvp.core.world.schematic.SchematicRenderer;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.core.world.schematic.ghost.GhostPreview;
import me.mykindos.betterpvp.core.world.schematic.ghost.GhostPreviews;
import me.mykindos.betterpvp.structure.Schematic;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * /structure pastes a saved build where the builder stands, part of one layer by layer, or a ghost of it only they can
 * see where they look. Each paste can be undone, the latest first.
 */
@DisplayName("The /structure sub-commands")
class StructureCommandsTest {

    private ServerMock server;
    private WorldMock world;
    private Builder builder;
    private final SchematicService schematics = mock(SchematicService.class);
    private final StructurePasteHistory history = new StructurePasteHistory();
    private SchematicRenderer renderer;
    private Schematic tower;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("build");
        builder = new Builder(server);
        server.addPlayer(builder);
        builder.teleport(new Location(world, 0.5, 70, 0.5, 0, 0));
        renderer = new SchematicRenderer(mock(BlockBatchStore.class));
        // Three stone blocks stacked, anchored at the bottom one
        tower = new Schematic(1, 3, 1, List.of(stone(0), stone(1), stone(2)));
        when(schematics.load("tower")).thenReturn(Optional.of(tower));
        when(schematics.load("missing")).thenReturn(Optional.empty());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static Schematic.PlacedBlock stone(int y) {
        return new Schematic.PlacedBlock(0, y, 0, Material.STONE.createBlockData());
    }

    private String said() {
        final List<String> lines = new ArrayList<>();
        Component line;
        while ((line = builder.nextComponentMessage()) != null) {
            lines.add(PlainTextComponentSerializer.plainText().serialize(line));
        }
        return String.join("\n", lines);
    }

    private Material at(int y) {
        return world.getBlockAt(0, y, 0).getType();
    }

    @Test
    @DisplayName("paste builds the structure where the builder stands, and undo puts back what was there")
    void pasteAndUndo() {
        world.getBlockAt(0, 71, 0).setType(Material.OAK_PLANKS);
        new StructurePasteSubCommand(schematics, renderer, history).execute(builder, mock(Client.class), "tower");

        assertEquals(List.of(Material.STONE, Material.STONE, Material.STONE), List.of(at(70), at(71), at(72)));
        assertTrue(said().contains("Pasted tower: 3 blocks"));

        final StructureUndoSubCommand undo = new StructureUndoSubCommand(renderer, history);
        undo.execute(builder, mock(Client.class));

        assertEquals(List.of(Material.AIR, Material.OAK_PLANKS, Material.AIR), List.of(at(70), at(71), at(72)));
        assertTrue(said().contains("Undid a paste of 3 blocks"));

        undo.execute(builder, mock(Client.class));
        assertTrue(said().contains("Nothing to undo"));
    }

    @Test
    @DisplayName("paste, layers and ghost say so when there's no structure by that name or no name at all")
    void unknownStructure() {
        final StructurePasteSubCommand paste = new StructurePasteSubCommand(schematics, renderer, history);
        final StructureLayersSubCommand layers = new StructureLayersSubCommand(schematics, renderer, history);
        final StructureGhostSubCommand ghost = new StructureGhostSubCommand(schematics, mock(GhostPreviews.class));

        paste.execute(builder, mock(Client.class));
        assertTrue(said().contains("Usage: /structure paste <name>"));
        paste.execute(builder, mock(Client.class), "missing");
        assertTrue(said().contains("No structure called 'missing'"));
        layers.execute(builder, mock(Client.class), "tower");
        assertTrue(said().contains("Usage: /structure layers <name> <count>"));
        layers.execute(builder, mock(Client.class), "missing", "1");
        assertTrue(said().contains("No structure called 'missing'"));
        layers.execute(builder, mock(Client.class), "tower", "two");
        assertTrue(said().contains("'two' is not a number"));
        ghost.execute(builder, mock(Client.class), "missing");
        assertTrue(said().contains("No structure called 'missing'"));
        assertEquals(Material.AIR, at(70));
    }

    @Test
    @DisplayName("layers builds only the bottom layers asked for, never more than the structure has, and can be undone")
    void layers() {
        final StructureLayersSubCommand layers = new StructureLayersSubCommand(schematics, renderer, history);

        layers.execute(builder, mock(Client.class), "tower", "2");
        assertEquals(List.of(Material.STONE, Material.STONE, Material.AIR), List.of(at(70), at(71), at(72)));
        assertTrue(said().contains("Pasted 2 of 3 layers of tower"));

        new StructureUndoSubCommand(renderer, history).execute(builder, mock(Client.class));
        assertEquals(Material.AIR, at(70));

        layers.execute(builder, mock(Client.class), "tower", "99");
        assertTrue(said().contains("Pasted 3 of 3 layers"));
    }

    @Test
    @DisplayName("undo can't put back a paste whose world has since unloaded")
    void undoUnloadedWorld() {
        history.record(builder.getUniqueId(), server.addSimpleWorld("gone"), List.of());
        server.removeWorld((WorldMock) server.getWorld("gone"));

        new StructureUndoSubCommand(renderer, history).execute(builder, mock(Client.class));

        assertTrue(said().contains("world is no longer loaded"));
    }

    @Test
    @DisplayName("only the ten latest pastes of each builder can be undone")
    void historyKeepsTen() {
        final List<List<Schematic.PlacedBlock>> pastes = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            final List<Schematic.PlacedBlock> paste = List.of(new Schematic.PlacedBlock(i, 0, 0,
                    Material.STONE.createBlockData()));
            pastes.add(paste);
            history.record(builder.getUniqueId(), world, paste);
        }

        final List<List<Schematic.PlacedBlock>> undone = new ArrayList<>();
        Optional<StructurePasteHistory.Paste> next;
        while ((next = history.takeLatest(builder.getUniqueId())).isPresent()) {
            undone.add(next.get().getUndo());
        }

        assertEquals(10, undone.size());
        assertEquals(pastes.get(11), undone.getFirst());
        assertEquals(pastes.get(2), undone.getLast());
        assertTrue(history.takeLatest(UUID.randomUUID()).isEmpty());
    }

    @Test
    @DisplayName("ghost shows the structure on top of the block looked at, green where it fits and red where blocked")
    void ghost() {
        final GhostPreviews previews = mock(GhostPreviews.class);
        final GhostPreview preview = mock(GhostPreview.class);
        when(previews.open(builder, tower)).thenReturn(preview);
        when(preview.displayCount(anyInt())).thenReturn(3);
        final StructureGhostSubCommand ghost = new StructureGhostSubCommand(schematics, previews);
        builder.target = world.getBlockAt(5, 69, 5);

        ghost.execute(builder, mock(Client.class), "tower");

        verify(preview).setValid(true);
        verify(preview).show(new Location(world, 5, 70, 5, 0, 0), 0);
        assertTrue(said().contains("Showing tower as 3 display(s) for 3 block(s). It fits."));

        world.getBlockAt(5, 72, 5).setType(Material.STONE);
        ghost.execute(builder, mock(Client.class), "tower");
        verify(preview).setValid(false);
        assertTrue(said().contains("It is blocked."));

        ghost.execute(builder, mock(Client.class));
        verify(previews).close(builder);
        assertTrue(said().contains("Ghost cleared."));
    }

    @Test
    @DisplayName("ghost needs a block in reach to stand the structure on")
    void ghostNeedsATarget() {
        final GhostPreviews previews = mock(GhostPreviews.class);

        new StructureGhostSubCommand(schematics, previews).execute(builder, mock(Client.class), "tower");

        assertTrue(said().contains("Look at a block to place the ghost on."));
        verify(previews, never()).open(any(), any());
    }

    @Test
    @DisplayName("blueprint hands over the blueprint of a known structure type, and names an unknown one")
    void blueprint() {
        final StructureCatalogue catalogue = new StructureCatalogue();
        catalogue.register(new TestStructureType("hall"));
        final BlueprintSessions blueprints = mock(BlueprintSessions.class);
        when(blueprints.blueprintFor(any())).thenReturn(new ItemStack(Material.PAPER));
        final StructureBlueprintSubCommand command = new StructureBlueprintSubCommand(catalogue, blueprints);

        command.execute(builder, mock(Client.class), "hall");
        assertTrue(builder.getInventory().contains(Material.PAPER));
        assertTrue(ComponentKeys.hasKey(builder.nextComponentMessage(), "core.construction.command.blueprint.given"));

        command.execute(builder, mock(Client.class), "barn");
        assertTrue(ComponentKeys.hasKey(builder.nextComponentMessage(), "core.construction.command.blueprint.unknown"));

        command.execute(builder, mock(Client.class));
        assertTrue(ComponentKeys.hasKey(builder.nextComponentMessage(), "core.construction.command.blueprint.usage"));
    }

    /** A builder whose target block is set by the test, as MockBukkit traces no rays. */
    private static final class Builder extends PlayerMock {

        private Block target;

        private Builder(ServerMock server) {
            super(server, "Builder");
        }

        @Override
        public Block getTargetBlockExact(int maxDistance) {
            return target;
        }
    }
}
