package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Staff commands: messaging and replying across the network, vanish, broadcasts, custom effects and items, finding,
 * freezing, kicking and sending players, viewing inventories and item info, searching and purging logs, switching
 * servers, setting the spawn, testing dialogs, showing which server and role a player is on, and /core for
 * reloading core and republishing the content manifest.
 */
public final class AdminCommandsFeature implements Feature {

    private final List<Command> commands;
    private final NetworkCompletions completions;

    @Inject
    AdminCommandsFeature(AdminMessageCommand adminMessageCommand,
            AdminReplyCommand adminReplyCommand,
            AdminVanishCommand adminVanishCommand,
            BroadcastCommand broadcastCommand,
            CoreCommand coreCommand,
            CustomEffectCommand customEffectCommand,
            CustomGiveCommand customGiveCommand,
            DialogTestCommand dialogTestCommand,
            FindCommand findCommand,
            FreezeCommand freezeCommand,
            InvSeeCommand invSeeCommand,
            ItemInfoCommand itemInfoCommand,
            KickCommand kickCommand,
            LogPurgeCommand logPurgeCommand,
            SearchCommand searchCommand,
            SendCommand sendCommand,
            ServerCommand serverCommand,
            SetSpawnCommand setSpawnCommand,
            WhereAmICommand whereAmICommand,
            NetworkCompletions completions) {
        this.completions = completions;
        this.commands = List.of(adminMessageCommand, adminReplyCommand, adminVanishCommand, broadcastCommand,
                coreCommand, customEffectCommand, customGiveCommand, dialogTestCommand, findCommand, freezeCommand,
                invSeeCommand, itemInfoCommand, kickCommand, logPurgeCommand, searchCommand, sendCommand, serverCommand,
                setSpawnCommand, whereAmICommand);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

    /** Keeps the network-wide name and server completions the admin commands offer fresh. */
    @Override
    public Collection<Object> tickers() {
        return List.of(completions);
    }
}
