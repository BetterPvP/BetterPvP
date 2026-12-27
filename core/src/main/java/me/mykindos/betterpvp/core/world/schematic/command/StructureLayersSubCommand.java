package me.mykindos.betterpvp.core.world.schematic.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.schematic.LayerPlan;
import me.mykindos.betterpvp.core.world.schematic.Schematic;
import me.mykindos.betterpvp.core.world.schematic.SchematicPlacement;
import me.mykindos.betterpvp.core.world.schematic.SchematicRenderer;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * {@code /structure layers <name> <count>} pastes only the first {@code count} layers of a structure where you stand,
 * the way it would look part way through being built, so a builder can check how their {@code layer:<n>} markers order
 * it. Taken back out with {@code /structure undo}.
 */
@Singleton
@BrigadierSubCommand(StructureCommand.class)
public class StructureLayersSubCommand extends BrigadierCommand {

    private final CommandArgument<Integer> count = CommandArgument.of("count", () -> IntegerArgumentType.integer(0));

    private final SchematicService schematics;
    private final SchematicRenderer renderer;
    private final StructurePasteHistory history;

    @Inject
    public StructureLayersSubCommand(ClientManager clientManager, SchematicService schematics, SchematicRenderer renderer,
                                     StructurePasteHistory history) {
        super(clientManager, "layers", "core.command.structure.layers.description");
        this.schematics = schematics;
        this.renderer = renderer;
        this.history = history;
        playerOnly(this::run, StructureCommand.NAME, count);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final String name = input.get(StructureCommand.NAME);
        final Optional<Schematic> loaded = schematics.load(name);
        if (loaded.isEmpty()) {
            UtilMessage.message(player, StructureCommand.PREFIX, Translations.component("core.command.structure.not-found",
                    Component.text(name)).color(NamedTextColor.RED));
            return;
        }
        final LayerPlan plan = LayerPlan.of(loaded.get());
        final SchematicPlacement placement = SchematicPlacement.facing(loaded.get(), player.getLocation());
        final int shown = Math.clamp(input.get(count), 0, plan.size());
        final List<Schematic.PlacedBlock> undo = new ArrayList<>();
        for (int layer = 0; layer < shown; layer++) {
            undo.addAll(renderer.paste(placement, plan.layer(layer)));
        }
        history.record(player.getUniqueId(), player.getWorld(), undo);
        UtilMessage.message(player, StructureCommand.PREFIX, "core.command.structure.layers.pasted",
                Component.text(shown, NamedTextColor.GREEN), Component.text(plan.size(), NamedTextColor.GREEN),
                Component.text(name, NamedTextColor.GREEN));
    }
}
