package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.tutorial.ClanTutorialBook;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierTutorialSubCommand extends ClanBrigadierCommand {

    @Inject
    protected BrigadierTutorialSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "tutorial", "clans.command.tutorial.description");
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player executor = input.player();
        executor.openBook(ClanTutorialBook.localizedBook(executor));
    }
}
