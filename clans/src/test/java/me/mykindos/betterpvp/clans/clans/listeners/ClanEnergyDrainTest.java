package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.protocol.ClanCounters;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanEnergyDrainTest {

    private final UUID member = UUID.randomUUID();
    private final ClanWriter writer = mock(ClanWriter.class);
    private final List<ClanDisbandEvent> disbanded = new CopyOnWriteArrayList<>();
    private Clan clan;
    private ClanManager clanManager;
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        final PluginManager plugins = mock(PluginManager.class);
        doAnswer(call -> {
            if (call.getArgument(0) instanceof ClanDisbandEvent event) {
                disbanded.add(event);
            }
            return null;
        }).when(plugins).callEvent(any());
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
        clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(1L);
        when(clan.getMembers()).thenReturn(new ArrayList<>(List.of(
                new ClanMember(member, ClanMember.MemberRank.LEADER, "Steve"))));
        when(clan.getTerritory()).thenReturn(new ArrayList<>());
        when(clan.isOnline()).thenReturn(false);
        when(clan.getEnergy()).thenReturn(1);
        final Map<Long, Clan> held = new ConcurrentHashMap<>(Map.of(1L, clan));
        clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        when(clanManager.getObjects()).thenReturn(held);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("A clan whose member plays on another server keeps its energy here")
    void aMemberOnAnotherServerKeepsTheClansEnergy() throws Exception {
        // This is server B. The member is online, but on server A.
        final ClanEnergyListener listener = listener(roster(new PlayerWhereabouts(member, "Steve", "proxy-1", "A")));

        listener.processClanEnergy();

        verify(writer, never()).drainEnergy(any(), anyLong());
        verify(clan, never()).setEnergy(anyInt());
        assertTrue(disbanded.isEmpty());
    }

    @Test
    @DisplayName("A clan with nobody online is drained for the period, and disbanded only where the drain emptied it")
    void anOfflineClanIsDrainedAndDisbandedWhereTheDrainLanded() {
        final long now = 1_000 * ClanCounters.ENERGY_DRAIN_PERIOD_MILLIS + 42;
        when(writer.drainEnergy(clan, 1_000)).thenReturn(CompletableFuture.completedFuture(OptionalInt.empty()));
        final ClanEnergyDrain elsewhere = drain(roster());

        elsewhere.drain(now);

        verify(writer).drainEnergy(clan, 1_000);
        assertTrue(disbanded.isEmpty(), "Another server drained it, so this one leaves the disband to that one");

        when(writer.drainEnergy(clan, 1_000)).thenReturn(CompletableFuture.completedFuture(OptionalInt.of(0)));
        drain(roster()).drain(now);

        assertEquals(1, disbanded.size());
        assertEquals(clan, disbanded.getFirst().getClan());
    }

    @Test
    @DisplayName("Nothing drains when the network cannot say who is online")
    void nothingDrainsWithoutTheRoster() {
        final NetworkRoster unreachable = () -> CompletableFuture.failedFuture(new IllegalStateException("down"));

        drain(unreachable).drain(System.currentTimeMillis());

        verify(writer, never()).drainEnergy(any(), anyLong());
    }

    private ClanEnergyListener listener(NetworkRoster roster) throws Exception {
        // Energy drains by default
        @SuppressWarnings("unchecked")
        final TypedConfig<ClanEnergyConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(ClanEnergyConfig.read(new ExtendedYamlConfiguration()));
        return new ClanEnergyListener(mock(Clans.class), clanManager, mock(ClientManager.class),
                mock(BlockTagManager.class), mock(EffectManager.class), drain(roster), config);
    }

    private ClanEnergyDrain drain(NetworkRoster roster) {
        return new ClanEnergyDrain(mock(Clans.class), clanManager, writer, roster);
    }

    private static NetworkRoster roster(PlayerWhereabouts... online) {
        return () -> CompletableFuture.completedFuture(List.of(online));
    }
}
