package me.mykindos.betterpvp.clans.clans;

import com.mojang.brigadier.exceptions.CommandExceptionType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.commands.arguments.EnglishClanCommandMessages;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.core.command.brigadier.arguments.ArgumentException;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember.MemberRank;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.Zones;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Answers;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * What each clan rule refuses, one case per refusal.
 */
@DisplayName("Clan rules")
class ClanRulesTest {

    private final ClanManager clanManager = mock(ClanManager.class, Answers.CALLS_REAL_METHODS);
    private final ZoneManager zoneManager = mock(ZoneManager.class);
    private final InviteHandler inviteHandler = mock(InviteHandler.class);
    private final Clan red = clan("Red");
    private final Clan blue = clan("Blue");
    private final Player player = mock(Player.class);
    private final Location location = mock(Location.class);
    private final World world = mock(World.class);
    private final Chunk chunk = mock(Chunk.class);
    private final List<ClanTerritory> territory = new ArrayList<>();
    private EnglishClanCommandMessages messages;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        messages = EnglishClanCommandMessages.open();
        setField("zoneManager", zoneManager);
        setField("inviteHandler", inviteHandler);

        when(player.getLocation()).thenReturn(location);
        when(chunk.getWorld()).thenReturn(world);
        when(chunk.getEntities()).thenReturn(new Entity[0]);
        when(world.getName()).thenReturn("world");
        when(red.getTerritory()).thenReturn(territory);
        doReturn(5).when(clanManager).getMaximumClaimsForClan(red);
        doReturn(Optional.empty()).when(clanManager).getClanByChunk(chunk);
        doReturn(false).when(clanManager).adjacentToWorldBorder(chunk);
        doReturn(false).when(clanManager).adjacentOtherClans(chunk, red);
        doReturn(true).when(clanManager).adjacentToOwnClan(chunk, red);
        doReturn(0L).when(clanManager).getRemainingClaimCooldown(chunk);
    }

    @AfterEach
    void tearDown() {
        messages.close();
    }

    private void setField(String name, Object value) throws ReflectiveOperationException {
        final Field field = ClanManager.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(clanManager, value);
    }

    private static Clan clan(String name) {
        final Clan clan = mock(Clan.class);
        when(clan.getName()).thenReturn(name);
        return clan;
    }

    private static ClanMember member(MemberRank rank) {
        return new ClanMember(UUID.randomUUID(), rank, rank.getName());
    }

    private static void assertRefused(CommandExceptionType expected, Executable check) {
        assertSame(expected, assertThrows(CommandSyntaxException.class, check).getType());
    }

    private static boolean allows(Executable check) {
        try {
            check.execute();
            return true;
        } catch (CommandSyntaxException refused) {
            assertSame(ClanArgumentException.MEMBER_CANNOT_ACTION_MEMBER_RANK, refused.getType());
            return false;
        } catch (Throwable unexpected) {
            throw new AssertionError(unexpected);
        }
    }

    @ParameterizedTest(name = "{0} on {1}: kick or demote {2}, promote {3}")
    @CsvSource({
            "ADMIN,  RECRUIT, true,  true",
            "ADMIN,  MEMBER,  true,  false",
            "ADMIN,  ADMIN,   false, false",
            "ADMIN,  LEADER,  false, false",
            "LEADER, RECRUIT, true,  true",
            "LEADER, MEMBER,  true,  true",
            "LEADER, ADMIN,   true,  true",
            "LEADER, LEADER,  false, false"})
    void ranks(MemberRank origin, MemberRank target, boolean canKickOrDemote, boolean canPromote) {
        assertEquals(canKickOrDemote, allows(() -> clanManager.targetIsLowerRankThrow(member(origin), member(target))));
        assertEquals(canPromote, allows(() -> clanManager.canPromoteThrow(member(origin), member(target))));
    }

    @Test
    @DisplayName("a member can't act on themselves")
    void refusesSelf() {
        final ClanMember leader = member(MemberRank.LEADER);
        assertRefused(ClanArgumentException.MEMBER_CLAN_CANNOT_ACTION_SELF, () -> clanManager.targetIsLowerRankThrow(leader, leader));
        assertRefused(ClanArgumentException.MEMBER_CLAN_CANNOT_ACTION_SELF, () -> clanManager.canPromoteThrow(leader, leader));
    }

    @Test
    @DisplayName("neutral is for allies and enemies, not neutral clans or the clan itself")
    void neutral() {
        assertRefused(ClanArgumentException.CLAN_MUST_NOT_BE_SAME, () -> clanManager.canNeutralThrow(red, red));
        assertRefused(ClanArgumentException.CLAN_NOT_ALLY_OR_ENEMY_OF_CLAN, () -> clanManager.canNeutralThrow(red, blue));

        when(red.isAllied(blue)).thenReturn(true);
        assertDoesNotThrow(() -> clanManager.canNeutralThrow(red, blue));

        when(red.isAllied(blue)).thenReturn(false);
        when(red.isEnemy(blue)).thenReturn(true);
        assertDoesNotThrow(() -> clanManager.canNeutralThrow(red, blue));

        when(inviteHandler.isInvited(blue, red, "Neutral")).thenReturn(true);
        assertRefused(ArgumentException.TARGET_ALREADY_INVITED_BY_ORIGIN_TYPE, () -> clanManager.canNeutralThrow(red, blue));
    }

    private void assertClaimRefused(CommandExceptionType expected) {
        assertRefused(expected, () -> clanManager.canClaimThrow(player, red, chunk));
    }

    private void assertClaims() {
        assertDoesNotThrow(() -> clanManager.canClaimThrow(player, red, chunk));
    }

    @Test
    @DisplayName("unowned land in the main world can be claimed, zoned as wilderness or not zoned")
    void claimsWilderness() {
        assertClaims();

        final Zone wilderness = mock(Zone.class);
        when(wilderness.hasTag(Zones.WILDERNESS)).thenReturn(true);
        when(zoneManager.getZoneAt(location)).thenReturn(wilderness);
        assertClaims();
    }

    @ParameterizedTest
    @CsvSource({"bossworld", "world_nether", "events"})
    @DisplayName("only the main world can be claimed")
    void claimRefusesOtherWorlds(String name) {
        when(world.getName()).thenReturn(name);
        assertClaimRefused(ClanArgumentException.CANNOT_CLAIM_WORLD);
    }

    @Test
    @DisplayName("a clan at its claim limit can't claim more")
    void claimRefusesAtLimit() {
        territory.addAll(Collections.nCopies(4, mock(ClanTerritory.class)));
        assertClaims();

        territory.add(mock(ClanTerritory.class));
        assertClaimRefused(ClanArgumentException.CANNOT_CLAIM_MORE_TERRITORY);
    }

    @Test
    @DisplayName("a zone other than wilderness can't be claimed")
    void claimRefusesZones() {
        when(zoneManager.getZoneAt(location)).thenReturn(mock(Zone.class));
        assertClaimRefused(ClanArgumentException.CANNOT_CLAIM_ZONE);
    }

    @Test
    @DisplayName("a chunk next to the world border can't be claimed")
    void claimRefusesWorldBorder() {
        doReturn(true).when(clanManager).adjacentToWorldBorder(chunk);
        assertClaimRefused(ClanArgumentException.CANNOT_CLAIM_WORLD_BORDER);
    }

    @Test
    @DisplayName("owned land, land next to another clan and detached land can't be claimed")
    void claimRefusesByTerritory() {
        territory.add(mock(ClanTerritory.class));
        doReturn(false).when(clanManager).adjacentToOwnClan(chunk, red);
        assertClaimRefused(ClanArgumentException.MUST_CLAIM_TERRITORY_ADJACENT_TO_OWN_TERRITORY);

        doReturn(true).when(clanManager).adjacentOtherClans(chunk, red);
        assertClaimRefused(ClanArgumentException.CANNOT_CLAIM_ADJACENT_TO_OTHER_TERRITORY);

        doReturn(Optional.of(blue)).when(clanManager).getClanByChunk(chunk);
        assertClaimRefused(ClanArgumentException.CLAN_ALREADY_CLAIMS_TERRITORY);
    }

    @Test
    @DisplayName("land on claim cooldown can't be claimed")
    void claimRefusesOnCooldown() {
        doReturn(60_000L).when(clanManager).getRemainingClaimCooldown(chunk);
        assertClaimRefused(ClanArgumentException.TERRITORY_ON_CLAIM_COOLDOWN);
    }

    @Test
    @DisplayName("land with a hurtable player of another clan on it can't be claimed")
    void claimRefusesWithEnemies() {
        final Player enemy = mock(Player.class);
        when(chunk.getEntities()).thenReturn(new Entity[]{player, enemy});
        doReturn(true).when(clanManager).canHurt(any(), any());
        doReturn(Optional.of(blue)).when(clanManager).getClanByPlayer(enemy);
        assertClaimRefused(ClanArgumentException.CANNOT_CLAIM_WITH_ENEMIES);
    }

    @Test
    @DisplayName("joining is refused in another clan's land, unless it is safe or belongs to the joined clan")
    void joinLocation() {
        doReturn(false).when(clanManager).isSafe(location);
        doReturn(Optional.empty()).when(clanManager).getClanByLocation(location);
        assertDoesNotThrow(() -> clanManager.canJoinFromThrow(location, red));

        doReturn(Optional.of(red)).when(clanManager).getClanByLocation(location);
        assertDoesNotThrow(() -> clanManager.canJoinFromThrow(location, red));

        doReturn(Optional.of(blue)).when(clanManager).getClanByLocation(location);
        assertRefused(ClanArgumentException.JOIN_UNSAFE_LOCATION, () -> clanManager.canJoinFromThrow(location, red));

        doReturn(true).when(clanManager).isSafe(location);
        assertDoesNotThrow(() -> clanManager.canJoinFromThrow(location, red));
    }
}
