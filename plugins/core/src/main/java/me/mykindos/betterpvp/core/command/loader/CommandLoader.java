package me.mykindos.betterpvp.core.command.loader;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.command.SpigotCommandWrapper;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@CustomLog
/**
 * Registers a plugin's commands, built by its features, with Bukkit and the command manager, and reads each one's
 * enabled flag and required rank from the plugin's config.
 */
public class CommandLoader {

    protected final BPvPPlugin plugin;
    protected final CommandManager commandManager;
    protected final List<ICommand> tempCommands;
    private final ClientManager clientManager;

    public CommandLoader(BPvPPlugin plugin, CommandManager commandManager, ClientManager clientManager) {
        this.plugin = plugin;
        this.commandManager = commandManager;
        this.clientManager = clientManager;
        this.tempCommands = new ArrayList<>();
    }

    /**
     * Registers a command that was already built, along with the sub commands it holds.
     */
    public void load(Command command) {
        try {
            register(command);
            loadSubCommandsConfig(command, "command." + command.getName().toLowerCase() + ".");
            tempCommands.remove(command);
        } catch (Exception ex) {
            log.error("Failed to load command", ex).submit();
        }
    }

    private void register(Command command) {
        // The Bukkit command registration takes a plain string and is not per-viewer, so resolve the
        // description's translation key to English server-side here.
        final String description = PlainTextComponentSerializer.plainText()
                .serialize(Translations.render(command.getDescriptionComponent(), (Locale) null));
        SpigotCommandWrapper commandWrapper = new SpigotCommandWrapper(clientManager, command, command.getName(),
                description, "", command.getAliases());
        Bukkit.getCommandMap().register(command.getName(), commandWrapper);

        String enabledPath = "command." + command.getName().toLowerCase() + ".enabled";
        String rankPath = "command." + command.getName().toLowerCase() + ".requiredRank";

        boolean enabled = plugin.getConfig().getOrSaveBoolean(enabledPath, true);
        Rank rank = Rank.valueOf(plugin.getConfig().getOrSaveString(rankPath, "ADMIN").toUpperCase());

        command.setEnabled(enabled);
        command.setRequiredRank(rank);

        tempCommands.add(command);
        commandManager.addObject(command.getName().toLowerCase(), command);

        plugin.recordRegisteredCommand();
    }

    /** Re-reads the enabled flag and required rank of this plugin's commands under {@code packageName}. */
    public void reload(String packageName) {
        commandManager.getObjects().values().forEach(command -> {
            if (!command.getClass().getPackageName().contains(packageName)) return;
            String enabledPath = "command." + command.getName().toLowerCase() + ".enabled";
            String rankPath = "command." + command.getName().toLowerCase() + ".requiredRank";
            command.setEnabled(plugin.getConfig().getOrSaveBoolean(enabledPath, true));
            command.setRequiredRank(Rank.valueOf(plugin.getConfig().getOrSaveString(rankPath, "ADMIN").toUpperCase()));

            loadSubCommandsConfig(command, "command." + command.getName().toLowerCase() + ".");

        });
    }

    protected void loadSubCommandsConfig(ICommand command, String basePath) {
        command.getSubCommands().forEach(subCommand -> {
            String subBasePath = basePath + subCommand.getName() + ".";
            String enabledPath = subBasePath + ".enabled";
            String rankPath = subBasePath + ".requiredRank";

            subCommand.setEnabled(plugin.getConfig().getOrSaveBoolean(enabledPath, true));
            subCommand.setRequiredRank(Rank.valueOf(plugin.getConfig().getOrSaveString(rankPath, "ADMIN").toUpperCase()));

            loadSubCommandsConfig(subCommand, subBasePath);
        });
    }
}
