package me.mykindos.betterpvp.core.command.commands.admin.zone;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Root {@code /zone} command for zone tooling. Holds the {@code list} subcommand and the {@code discovery} group; left
 * open for future zone subcommands. Defaults to the ADMIN rank via the command loader config.
 */
@Singleton
public class ZoneCommand extends Command {

    static final String PREFIX = "core.prefix.zones";

    @Inject
    ZoneCommand(ZoneListSubCommand list, ZoneDiscoverySubCommand discovery) {
        subCommands.add(list);
        subCommands.add(discovery);
    }

    @Override
    public String getName() {
        return "zone";
    }

    @Override
    public String getDescription() {
        return "core.command.zone.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        usage(player, "/zone <list|discovery>");
    }

    static void usage(Player player, String syntax) {
        UtilMessage.message(player, PREFIX, Translations.component("core.command.zone.usage", Component.text(syntax)));
    }

    /** A red reply naming what went wrong in yellow, such as an unknown zone or player. */
    static void error(Player player, String key, String subject) {
        UtilMessage.message(player, PREFIX,
                Translations.component(key, Component.text(subject, NamedTextColor.YELLOW)).color(NamedTextColor.RED));
    }

    @Override
    public String getArgumentType(int argCount) {
        return argCount == 1 ? ArgumentType.SUBCOMMAND.name() : ArgumentType.NONE.name();
    }
}
