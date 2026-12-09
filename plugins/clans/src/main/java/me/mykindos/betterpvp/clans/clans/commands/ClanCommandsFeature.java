package me.mykindos.betterpvp.clans.clans.commands;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.clans.commands.chatcommands.AllyChatCommand;
import me.mykindos.betterpvp.clans.clans.commands.chatcommands.ClanChatCommand;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * {@code /clan} with its sub-commands, clan and ally chat, and the admin chunk inspector.
 */
public final class ClanCommandsFeature extends BaseFeature {

    @Inject
    ClanCommandsFeature(ClanCommand clan, ClanChatCommand clanChat, AllyChatCommand allyChat, ChunkPDCCommand chunkPdc) {
        command(clan, clanChat, allyChat, chunkPdc);
    }

}
