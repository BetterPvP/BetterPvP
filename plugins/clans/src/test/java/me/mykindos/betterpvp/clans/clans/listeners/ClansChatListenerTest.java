package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.network.NetworkChannels;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Who on this server hears clan and ally chat said on another server")
class ClansChatListenerTest {

    private static final long CLAN_ID = 7;
    private static final long ALLY_ID = 8;

    private final Player member = mock(Player.class);
    private final Player allyMember = mock(Player.class);

    private NetworkChannels channels;
    private ClanManager clanManager;

    @BeforeEach
    void setUp() {
        final Clan ally = mock(Clan.class);
        when(ally.getMembersAsPlayers()).thenAnswer(call -> new ArrayList<>(List.of(allyMember)));

        final Clan clan = mock(Clan.class);
        when(clan.getMembersAsPlayers()).thenAnswer(call -> List.of(member));
        when(clan.getAlliances()).thenReturn(new ArrayList<>(List.of(new ClanAlliance(ally, false))));

        clanManager = mock(ClanManager.class);
        when(clanManager.getClanById(anyLong())).thenReturn(Optional.empty());
        when(clanManager.getClanById(CLAN_ID)).thenReturn(Optional.of(clan));
        when(clanManager.getClanById(ALLY_ID)).thenReturn(Optional.of(ally));

        channels = new NetworkChannels();
        new ClansChatListener(clanManager, mock(ClientManager.class), channels);
    }

    @Test
    @DisplayName("clan chat reaches the clan's members here and nobody else")
    void clanChatReachesTheClan() {
        assertEquals(List.of(member), List.copyOf(channels.audienceFor(ChatChannel.CLAN, String.valueOf(CLAN_ID))));
    }

    @Test
    @DisplayName("ally chat reaches the clan's members and its allies' members here")
    void allyChatReachesTheAlliance() {
        assertEquals(List.of(member, allyMember),
                List.copyOf(channels.audienceFor(ChatChannel.ALLIANCE, String.valueOf(CLAN_ID))));
    }

    @Test
    @DisplayName("a clan this server does not know reaches nobody")
    void anUnknownClanReachesNobody() {
        assertTrue(channels.audienceFor(ChatChannel.CLAN, "99").isEmpty());
        assertTrue(channels.audienceFor(ChatChannel.ALLIANCE, "99").isEmpty());
    }
}
