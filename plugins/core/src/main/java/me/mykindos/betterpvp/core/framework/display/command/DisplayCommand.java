package me.mykindos.betterpvp.core.framework.display.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

import java.util.List;

@Singleton
public class DisplayCommand extends Command {

    @Inject
    DisplayCommand(DisplaySelectSubCommand select, DisplayDeselectSubCommand deselect, DisplaySummonSubCommand summon,
                   DisplayRemoveSubCommand remove, DisplayTransformSubCommand transform,
                   DisplayInterpolationSubCommand interpolation) {
        subCommands.addAll(List.of(select, deselect, summon, remove, transform, interpolation));
    }

    @Override
    public String getName() {
        return "display";
    }

    @Override
    public String getDescription() {
        return "core.command.display.description";
    }

    @Override
    public boolean informInsufficientRank() {
        return false;
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length != 0) return;

        UtilMessage.message(player, "core.prefix.display", "core.display.help.header");
        UtilMessage.message(player, "core.prefix.display", "core.display.help.summon");
        UtilMessage.message(player, "core.prefix.display", "core.display.help.select");
        UtilMessage.message(player, "core.prefix.display", "core.display.help.deselect");
        UtilMessage.message(player, "core.prefix.display", "core.display.help.remove");
        UtilMessage.message(player, "core.prefix.display", "core.display.help.transform");
    }
}
