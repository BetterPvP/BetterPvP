package me.mykindos.betterpvp.core.components.clans;

import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * What any clan can say about its people and its neighbours: who of it is online, and whether another clan is an
 * ally, a trusted one or an enemy, matched by name whatever its case.
 */
@DisplayName("A clan's members and relations")
class ClanRelationsTest {

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static IClan clan(String name) {
        final IClan clan = mock(IClan.class, CALLS_REAL_METHODS);
        when(clan.getName()).thenReturn(name);
        when(clan.getMembers()).thenReturn(List.of());
        when(clan.getAlliances()).thenReturn(List.of());
        when(clan.getEnemies()).thenReturn(List.of());
        return clan;
    }

    @Test
    @DisplayName("only members who are online are its players, its audience and its online count")
    void onlineMembers() {
        final PlayerMock online = server.addPlayer("Online");
        final IClan clan = clan("Red");
        when(clan.getMembers()).thenReturn(List.of(
                new ClanMember(online.getUniqueId(), ClanMember.MemberRank.LEADER, "Online"),
                new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.RECRUIT, "Offline")));

        assertEquals(List.of(online), clan.getMembersAsPlayers());
        assertEquals(1, clan.getOnlineMemberCount());

        clan.asAudience().sendMessage(Component.text("rally"));
        assertEquals("rally", online.nextMessage());
    }

    @Test
    @DisplayName("an ally is found by name in any case, and trusted only if the alliance says so")
    void allies() {
        final IClan red = clan("Red");
        final IClan blue = clan("Blue");
        final IClan green = clan("Green");
        final ClanAlliance alliance = new ClanAlliance(blue, true);
        when(red.getAlliances()).thenReturn(List.of(alliance, new ClanAlliance(green, false)));

        assertTrue(red.isAllied(blue));
        assertFalse(red.isAllied(clan("Yellow")));
        assertSame(alliance, red.getAlliance(clan("BLUE")).orElseThrow());
        assertTrue(red.hasTrust(blue));
        assertFalse(red.hasTrust(green));
        assertFalse(red.hasTrust(clan("Yellow")));
    }

    @Test
    @DisplayName("an enemy is found by name in any case")
    void enemies() {
        final IClan red = clan("Red");
        final ClanEnemy enemy = new ClanEnemy(clan("Black"), 10);
        when(red.getEnemies()).thenReturn(List.of(enemy));

        assertTrue(red.isEnemy(clan("black")));
        assertFalse(red.isEnemy(clan("White")));
        assertSame(enemy, red.getEnemy(clan("BLACK")).orElseThrow());
        assertTrue(red.getEnemy(clan("White")).isEmpty());
    }

    @Test
    @DisplayName("dominance over an enemy stays between nothing and a hundred")
    void dominance() {
        final ClanEnemy enemy = new ClanEnemy(clan("Black"), 90);

        enemy.addDominance(25);
        assertEquals(100, enemy.getDominance());

        enemy.takeDominance(30);
        assertEquals(70, enemy.getDominance());

        enemy.takeDominance(500);
        assertEquals(0, enemy.getDominance());
    }
}
