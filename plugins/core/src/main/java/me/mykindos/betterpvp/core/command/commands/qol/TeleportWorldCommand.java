package me.mykindos.betterpvp.core.command.commands.qol;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.annotations.WithReflection;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.world.generator.VoidWorldGenerator;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.entity.Player;

@Singleton
public class TeleportWorldCommand extends Command {

    private static final String TELEPORT_PREFIX = "core.prefix.teleport";

    @WithReflection
    @Inject
    TeleportWorldCommand() {
        aliases.add("tpworld");
        aliases.add("tpw");
    }

    @Override
    public String getName() {
        return "teleportworld";
    }

    @Override
    public String getDescription() {
        return "core.command.teleport-world.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length > 0) {
            final String worldName = String.join(" ", args);
            World world = Bukkit.getWorld(worldName);
            if (world == null) {
                UtilMessage.message(player, TELEPORT_PREFIX, "core.command.teleportworld.creating");
                WorldCreator worldCreator = new WorldCreator(args[0]).generateStructures(false);
                if (args.length > 1) {
                    if (args[1].equalsIgnoreCase("void")) {
                        worldCreator.generator(new VoidWorldGenerator());
                    } else if (args[1].equalsIgnoreCase("flat")) {
                        worldCreator.type(WorldType.FLAT);
                    }
                }

                world = UtilWorld.createWorld(worldCreator);
            }

            if (world != null) {
                player.teleport(world.getSpawnLocation());
            } else {
                UtilMessage.message(player, TELEPORT_PREFIX, "core.command.teleportworld.failed");
            }
        } else {
            UtilMessage.message(player, TELEPORT_PREFIX, "core.command.teleportworld.usage");
        }
    }

    @Override
    public String getArgumentType(int arg) {
        if (arg == 1) {
            return ArgumentType.WORLD.name();
        }

        return ArgumentType.NONE.name();
    }
}