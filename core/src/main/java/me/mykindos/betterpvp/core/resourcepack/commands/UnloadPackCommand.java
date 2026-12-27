package me.mykindos.betterpvp.core.resourcepack.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackHandler;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /unloadpack <player> <pack>} takes a resource pack back off a player.
 */
@Singleton
public class UnloadPackCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<String> pack;

    private final ResourcePackHandler resourcePackHandler;

    @Inject
    public UnloadPackCommand(ClientManager clientManager, ResourcePackHandler resourcePackHandler) {
        super(clientManager, "unloadpack", "core.command.unload-pack.description");
        this.resourcePackHandler = resourcePackHandler;
        this.pack = LoadPackCommand.packArgument(resourcePackHandler);
        anySender(this::run, target, pack);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        final Player target = Bukkit.getPlayer(input.get(this.target));
        if (target == null) {
            return;
        }
        resourcePackHandler.getResourcePack(input.get(this.pack)).thenAccept(pack -> {
            if (pack == null) {
                UtilMessage.message(sender, Translations.component("core.command.resourcepack.not_found"));
                return;
            }
            target.removeResourcePack(pack.getUuid());
        });
    }
}
