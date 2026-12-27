package me.mykindos.betterpvp.clans.world;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Queues chunks in the main world for tree-respawn evaluation: {@code /treerespawn} queues the chunk the executor
 * stands in, {@code /treerespawn <chunkX> <chunkZ>} a loaded chunk by its coordinates, and {@code /treerespawn status}
 * shows the queue.
 */
@Singleton
public class TreeRespawnCommand extends BrigadierCommand {

    private final CommandArgument<Integer> chunkX = CommandArgument.of("chunkX", IntegerArgumentType::integer);
    private final CommandArgument<Integer> chunkZ = CommandArgument.of("chunkZ", IntegerArgumentType::integer);

    private final TreeRespawnManager treeRespawnManager;

    @Inject
    public TreeRespawnCommand(ClientManager clientManager, TreeRespawnManager treeRespawnManager) {
        super(clientManager, "treerespawn", "clans.command.tree-respawn.description");
        this.treeRespawnManager = treeRespawnManager;
        playerOnly(this::respawnCurrentChunk);
        anySender(this::status, literal("status"));
        anySender(this::respawnChunk, chunkX, chunkZ);
    }

    private void respawnCurrentChunk(PlayerInput input) {
        final Player player = input.player();
        if (mainWorld(player) == null) {
            return;
        }
        if (!player.getWorld().getName().equalsIgnoreCase(BPvPWorld.MAIN_WORLD_NAME)) {
            UtilMessage.message(player, "clans.prefix", "clans.command.tree-respawn.not-main-world");
            return;
        }
        queueAndReport(player, player.getChunk());
    }

    private void status(CommandInput input) {
        final CommandSender sender = input.sender();
        if (mainWorld(sender) != null) {
            UtilMessage.message(sender, "clans.prefix", "clans.command.tree-respawn.status",
                    Component.text(treeRespawnManager.getQueueSize(), NamedTextColor.YELLOW),
                    Component.text(treeRespawnManager.isEnabled(), NamedTextColor.YELLOW));
        }
    }

    private void respawnChunk(CommandInput input) {
        final CommandSender sender = input.sender();
        final World world = mainWorld(sender);
        if (world == null) {
            return;
        }
        final int chunkX = input.get(this.chunkX);
        final int chunkZ = input.get(this.chunkZ);
        if (!world.isChunkLoaded(chunkX, chunkZ)) {
            UtilMessage.message(sender, "clans.prefix", "clans.command.tree-respawn.chunk-not-loaded",
                    Component.text(chunkX, NamedTextColor.YELLOW), Component.text(chunkZ, NamedTextColor.YELLOW));
            return;
        }
        queueAndReport(sender, world.getChunkAt(chunkX, chunkZ));
    }

    /**
     * @return the main world, or {@code null} after telling the sender it is not loaded
     */
    private static World mainWorld(CommandSender sender) {
        final World world = Bukkit.getWorld(BPvPWorld.MAIN_WORLD_NAME);
        if (world == null) {
            UtilMessage.message(sender, "clans.prefix", "clans.command.tree-respawn.no-world");
        }
        return world;
    }

    private void queueAndReport(CommandSender sender, Chunk chunk) {
        final int sizeBefore = treeRespawnManager.getQueueSize();
        treeRespawnManager.queueChunk(chunk);
        final int sizeAfter = treeRespawnManager.getQueueSize();
        if (sizeAfter > sizeBefore) {
            UtilMessage.message(sender, "clans.prefix", "clans.command.tree-respawn.queued",
                    Component.text(chunk.getX(), NamedTextColor.YELLOW), Component.text(chunk.getZ(), NamedTextColor.YELLOW),
                    Component.text(sizeAfter, NamedTextColor.YELLOW));
        } else {
            UtilMessage.message(sender, "clans.prefix", "clans.command.tree-respawn.not-queued",
                    Component.text(chunk.getX(), NamedTextColor.YELLOW), Component.text(chunk.getZ(), NamedTextColor.YELLOW));
        }
    }
}
