package me.mykindos.betterpvp.clans.clans.commands;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.clans.commands.chatcommands.AllyChatCommand;
import me.mykindos.betterpvp.clans.clans.commands.chatcommands.ClanChatCommand;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * {@code /clan} with its sub-commands, clan and ally chat, and the admin chunk inspector.
 */
public final class ClanCommandsFeature implements Feature {

    private final List<Command> commands;

    @Inject
    ClanCommandsFeature(ClanCommand clan, ClanChatCommand clanChat, AllyChatCommand allyChat, ChunkPDCCommand chunkPdc) {
        this.commands = List.of(clan, clanChat, allyChat, chunkPdc);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
