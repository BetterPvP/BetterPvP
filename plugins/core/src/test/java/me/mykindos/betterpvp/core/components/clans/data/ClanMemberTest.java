package me.mykindos.betterpvp.core.components.clans.data;

import me.mykindos.betterpvp.core.components.clans.data.ClanMember.MemberRank;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Clan ranks go recruit, member, admin, leader, and a member holds every rank up to their own. */
@DisplayName("A clan member")
class ClanMemberTest {

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("holds every rank up to their own, and none above")
    void ranks() {
        final ClanMember admin = new ClanMember(UUID.randomUUID(), MemberRank.ADMIN, "Steve");

        assertTrue(admin.hasRank(MemberRank.RECRUIT));
        assertTrue(admin.hasRank(MemberRank.ADMIN));
        assertFalse(admin.hasRank(MemberRank.LEADER));
        assertTrue(MemberRank.LEADER.hasRank(MemberRank.MEMBER));
        assertFalse(MemberRank.RECRUIT.hasRank(MemberRank.MEMBER));
    }

    @Test
    @DisplayName("ranks are found by privilege, and named in title case with an initial for the icon")
    void names() {
        assertEquals(MemberRank.MEMBER, MemberRank.getRankByPrivilege(2));
        assertNull(MemberRank.getRankByPrivilege(9));
        assertEquals("Leader", MemberRank.LEADER.getName());

        final ClanMember recruit = new ClanMember(UUID.randomUUID(), MemberRank.RECRUIT, "Alex");
        assertEquals("Recruit", recruit.getName());
        assertEquals("<yellow>R.", recruit.getRoleIcon());
    }

    @Test
    @DisplayName("is the same member by player whatever their rank or name, and online when their player is")
    void identityAndPresence() {
        final PlayerMock online = server.addPlayer();
        final ClanMember member = new ClanMember(online.getUniqueId(), MemberRank.MEMBER, online.getName());
        final ClanMember promoted = new ClanMember(online.getUniqueId(), MemberRank.ADMIN, "renamed");

        assertEquals(member, promoted);
        assertEquals(member.hashCode(), promoted.hashCode());
        assertNotEquals(member, new ClanMember(UUID.randomUUID(), MemberRank.MEMBER, online.getName()));
        assertNotEquals(member, "member");
        assertTrue(member.isOnline());
        assertSame(online, member.getPlayer());
        assertFalse(new ClanMember(UUID.randomUUID(), MemberRank.MEMBER, "offline").isOnline());
    }
}
