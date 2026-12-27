package me.mykindos.betterpvp.core.framework.display.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Arrays;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.framework.display.DisplayEditorManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;

/**
 * {@code /display summon block <material>} spawns a block display where the executor stands and selects it.
 */
@Singleton
@BrigadierSubCommand(DisplayCommand.class)
public class DisplaySummonSubCommand extends BrigadierCommand {

    private final CommandArgument<String> block = CommandArgument.of("block", StringArgumentType::word)
            .suggests(source -> Arrays.stream(Material.values())
                    .filter(Material::isBlock)
                    .map(material -> material.getKey().getKey()));

    private final DisplayEditorManager displayEditorManager;

    @Inject
    public DisplaySummonSubCommand(ClientManager clientManager, DisplayEditorManager displayEditorManager) {
        super(clientManager, "summon", "core.command.display-summon.description");
        this.displayEditorManager = displayEditorManager;
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.display", "core.display.summon.usage"));
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.display", "core.display.summon.block_usage"),
                literal("block"));
        playerOnly(this::summonBlock, literal("block"), block);
    }

    private void summonBlock(PlayerInput input) {
        final Player player = input.player();
        final String blockName = input.get(block);
        final Material material = Material.matchMaterial(blockName);
        if (material == null) {
            UtilMessage.message(player, "core.prefix.display", "core.display.summon.invalid_block", Component.text(blockName));
            return;
        }
        final Location location = player.getLocation();
        location.setYaw(0);
        location.setPitch(0);
        final BlockDisplay display = player.getWorld().spawn(location, BlockDisplay.class);
        display.setBlock(Bukkit.createBlockData(material));
        displayEditorManager.selectDisplay(player, display);
        UtilMessage.message(player, "core.prefix.display", "core.display.summon.success");
    }
}
