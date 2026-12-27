package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.world.WorldHandler;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Sets the world's spawn where the executor stands, or saves a named spawn there.
 */
@Singleton
public class SetSpawnCommand extends BrigadierCommand {

    private final CommandArgument<String> name = CommandArgument.of("name", StringArgumentType::greedyString);

    private final Core core;
    private final WorldHandler worldHandler;

    @Inject
    public SetSpawnCommand(ClientManager clientManager, Core core, WorldHandler worldHandler) {
        super(clientManager, "setspawn", "core.command.set-spawn.description");
        this.core = core;
        this.worldHandler = worldHandler;
        playerOnly(this::setSpawn);
        playerOnly(this::setNamedSpawn, name);
    }

    private void setSpawn(PlayerInput input) {
        final Player player = input.player();
        player.getWorld().setSpawnLocation(player.getLocation());
        UtilMessage.message(player, "core.prefix.spawn", "core.command.setspawn.main.success");
    }

    private void setNamedSpawn(PlayerInput input) {
        final Player player = input.player();
        final String spawnName = input.get(name);
        worldHandler.getSpawnLocations().put(spawnName, player.getLocation());
        core.getConfig().set("spawns." + spawnName, UtilWorld.locationToString(player.getLocation(), false));
        core.saveConfig();
        UtilMessage.message(player, "core.prefix.spawn", Translations.component("core.command.setspawn.named.success",
                Component.text(spawnName),
                Component.text(UtilWorld.locationToString(player.getLocation()))));
    }
}
