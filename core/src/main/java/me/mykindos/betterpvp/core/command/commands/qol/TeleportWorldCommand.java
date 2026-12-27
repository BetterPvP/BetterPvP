package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.generator.VoidWorldGenerator;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.entity.Player;

/**
 * Teleports the executor to a world's spawn, creating the world first if it does not exist. A new world can be
 * made void or flat.
 */
@Singleton
public class TeleportWorldCommand extends BrigadierCommand {

    private final CommandArgument<String> world = CommandArgument.of("world", StringArgumentType::string)
            .suggests(source -> Bukkit.getWorlds().stream().map(World::getName));
    private final CommandArgument<String> type = CommandArgument.of("type", StringArgumentType::word)
            .suggestsWith((context, builder) -> {
                builder.suggest("void");
                builder.suggest("flat");
                return builder.buildFuture();
            });

    @Inject
    public TeleportWorldCommand(ClientManager clientManager) {
        super(clientManager, "teleportworld", "core.command.teleport-world.description");
        getAliases().add("tpworld");
        getAliases().add("tpw");
        playerOnly(input -> teleport(input.player(), input.get(world), ""), world);
        playerOnly(input -> teleport(input.player(), input.get(world),
                input.get(type)), world, type);
    }

    private static void teleport(Player player, String worldName, String type) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            UtilMessage.message(player, "core.prefix.teleport", "core.command.teleportworld.creating");
            final WorldCreator creator = new WorldCreator(worldName).generateStructures(false);
            if (type.equalsIgnoreCase("void")) {
                creator.generator(new VoidWorldGenerator());
            } else if (type.equalsIgnoreCase("flat")) {
                creator.type(WorldType.FLAT);
            }
            world = creator.createWorld();
        }
        if (world == null) {
            UtilMessage.message(player, "core.prefix.teleport", "core.command.teleportworld.failed");
            return;
        }
        player.teleport(world.getSpawnLocation());
    }
}
