package me.mykindos.betterpvp.clans.clans;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules {@link ClanManager} answers for the rest of Clans: how two clans relate, how much land a clan may hold, who
 * owns a chunk and the dominance a kill is worth.
 */
class ClanManagerRulesTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanManager manager;
    private ClanDominance dominance;
    private ClanClaimRules claims;
    private World world;
    private long nextId = 1;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        manager = harness.getComponent().clanManager();
        dominance = harness.getComponent().clanDominance();
        claims = harness.getComponent().clanClaimRules();
        world = harness.getServer().addSimpleWorld("world");
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void clansRelateBySelfAllianceTrustEnmityAndPillage() {
        final Clan wolves = clan("Wolves");
        final Clan bears = clan("Bears");
        final Clan crows = clan("Crows");
        final Clan foxes = clan("Foxes");
        final Clan owls = clan("Owls");
        wolves.getAlliances().add(new ClanAlliance(bears, false));
        bears.getAlliances().add(new ClanAlliance(wolves, true));
        wolves.getEnemies().add(new ClanEnemy(crows, 0));
        manager.getPillageHandler().startPillage(new Pillage(owls, wolves));

        assertEquals(ClanRelation.NEUTRAL, manager.getRelation(null, wolves));
        assertEquals(ClanRelation.NEUTRAL, manager.getRelation(wolves, null));
        assertEquals(ClanRelation.SELF, manager.getRelation(wolves, wolves));
        assertEquals(ClanRelation.ALLY_TRUST, manager.getRelation(wolves, bears), "Bears trust the Wolves");
        assertEquals(ClanRelation.ALLY, manager.getRelation(bears, wolves), "The Wolves don't trust the Bears");
        assertEquals(ClanRelation.ENEMY, manager.getRelation(wolves, crows));
        assertEquals(ClanRelation.PILLAGE, manager.getRelation(owls, wolves));
        assertEquals(ClanRelation.PILLAGE, manager.getRelation(wolves, owls), "Either side of a pillage");
        assertEquals(ClanRelation.NEUTRAL, manager.getRelation(wolves, foxes));
    }

    @Test
    void claimsGrowWithMembersUpToTheCap() {
        final Clan clan = clan("Wolves");
        assertEquals(3, claims.getMaximumClaimsForClan(clan), "Base claims");

        addMembers(clan, 4);
        assertEquals(7, claims.getMaximumClaimsForClan(clan), "One more per member");

        addMembers(clan, 4);
        assertEquals(9, claims.getMaximumClaimsForClan(clan), "Capped");
    }

    @Test
    void aChunkBelongsToTheClanItsTagNames() {
        final Clan wolves = clan("Wolves");
        final Chunk owned = world.getChunkAt(0, 0);
        claim(owned, wolves);

        assertEquals(wolves, manager.getClanByChunk(owned).orElseThrow());
        assertEquals(wolves, manager.getClanByLocation(owned.getBlock(1, 64, 1).getLocation()).orElseThrow());
        assertTrue(manager.getClanByChunk(world.getChunkAt(5, 5)).isEmpty());
    }

    @Test
    void aClaimIsCheckedAgainstItsNeighbours() {
        final Clan wolves = clan("Wolves");
        final Clan bears = clan("Bears");
        claim(world.getChunkAt(0, 0), wolves);
        claim(world.getChunkAt(3, 3), bears);

        assertTrue(claims.adjacentToOwnClan(world.getChunkAt(0, 1), wolves));
        assertFalse(claims.adjacentToOwnClan(world.getChunkAt(1, 1), wolves), "Diagonals don't connect a claim");
        assertTrue(claims.adjacentOtherClans(world.getChunkAt(2, 2), wolves), "Diagonals count as touching another clan");
        assertFalse(claims.adjacentOtherClans(world.getChunkAt(1, 0), wolves), "Its own land doesn't");
    }

    @Test
    void onlyTheOutermostChunksTouchTheWorldBorder() {
        world.getWorldBorder().setCenter(0, 0);
        world.getWorldBorder().setSize(64);

        assertTrue(claims.adjacentToWorldBorder(world.getChunkAt(-2, 0)));
        assertTrue(claims.adjacentToWorldBorder(world.getChunkAt(1, 0)));
        assertTrue(claims.adjacentToWorldBorder(world.getChunkAt(0, -2)));
        assertFalse(claims.adjacentToWorldBorder(world.getChunkAt(0, 0)));
        assertFalse(claims.adjacentToWorldBorder(world.getChunkAt(-1, 0)));
    }

    @Test
    void aClaimCooldownRunsDownAndThenReadsAsNone() {
        final Chunk chunk = world.getChunkAt(0, 0);
        assertEquals(0, claims.getRemainingClaimCooldown(chunk));

        claims.setClaimCooldown(chunk, 60_000);
        final long remaining = claims.getRemainingClaimCooldown(chunk);
        assertTrue(remaining > 0 && remaining <= 60_000, "Remaining " + remaining);

        claims.setClaimCooldown(chunk, -1);
        assertEquals(0, claims.getRemainingClaimCooldown(chunk));
    }

    @Test
    void aDisbandedClaimWaitsTheConfiguredCooldown() {
        final Chunk chunk = world.getChunkAt(2, 2);

        claims.applyDisbandClaimCooldown(new ClanTerritory("world/ 2/ 2"));

        final long remaining = claims.getRemainingClaimCooldown(chunk);
        assertTrue(remaining > 899_000 && remaining <= 900_000, "Remaining " + remaining);
    }

    @Test
    void aClanIsFoundByOneOfItsChunks() {
        final Clan wolves = clan("Wolves");
        wolves.getTerritory().add(new ClanTerritory("world/4/5"));

        assertEquals(wolves, manager.getClanByChunkString("WORLD/4/5").orElseThrow());
        assertTrue(manager.getClanByChunkString("world/4/6").isEmpty());
    }

    @Test
    void playersInTheSameClanAreMembersAndAlliesAreAllies() {
        final PlayerMock wolf = harness.join("Wolf");
        final PlayerMock packmate = harness.join("Packmate");
        final PlayerMock bear = harness.join("Bear");
        final PlayerMock loner = harness.join("Loner");
        final Clan wolves = clan("Wolves", wolf, packmate);
        final Clan bears = clan("Bears", bear);
        wolves.getAlliances().add(new ClanAlliance(bears, false));

        assertTrue(manager.isClanMember(wolf, packmate));
        assertFalse(manager.isClanMember(wolf, bear));
        assertFalse(manager.isClanMember(wolf, loner));
        assertTrue(manager.isAlly(wolf, bear));
        assertTrue(manager.isAlly(loner, loner), "Everyone is their own ally");
        assertFalse(manager.isAlly(wolf, loner));
        assertEquals(List.of(wolf.getUniqueId(), packmate.getUniqueId(), bear.getUniqueId()),
                manager.getAllies(wolf).stream().map(ClanMember::getUuid).toList());
        assertTrue(manager.getAllies(loner).isEmpty());
    }

    @Test
    void aClanWithoutAnEnemyGivesNoDominance() {
        final Clan wolves = clan("Wolves");
        final Clan bears = clan("Bears");

        assertEquals(0, dominance.applyDominance(null, wolves));
        assertEquals(0, dominance.applyDominance(wolves, wolves));
        assertEquals(0, dominance.applyDominance(wolves, bears), "Not enemies");
    }

    @Test
    void aKillIsWorthTheFixedDominanceUnlessScaled() {
        assertEquals(5.0, dominance.getDominanceForKill(1, 4), "Fixed by default");

        setRule("clans.dominance.fixed.enabled", false);

        // Read from the seeded scale by how many more the killers were than the killed, capped at the clan size
        assertEquals(5.0, dominance.getDominanceForKill(4, 4), "An even fight");
        assertEquals(4.5, dominance.getDominanceForKill(1, 4), "Three more killers");
        assertEquals(3.5, dominance.getDominanceForKill(1, 20), "Outnumbering by a whole clan or more");
        assertEquals(5.0, dominance.getDominanceForKill(6, 2), "Outnumbered killers get no more than an even fight");
    }

    @Test
    void theDominanceTagShowsWhoIsAheadAndWhetherTheNextKillPillages() {
        final Clan wolves = clan("Wolves");
        final Clan bears = clan("Bears");
        final ClanEnemy wolvesOnBears = new ClanEnemy(bears, 0);
        final ClanEnemy bearsOnWolves = new ClanEnemy(wolves, 0);
        wolves.getEnemies().add(wolvesOnBears);
        bears.getEnemies().add(bearsOnWolves);

        assertEquals("", dominance.getDominanceString(wolves, bears));

        wolvesOnBears.setDominance(40);
        assertEquals("<gray> (<green>+40.0%<gray>)", dominance.getDominanceString(wolves, bears));
        assertEquals("<gray> (<red>-40.0%<gray>)", dominance.getDominanceString(bears, wolves));

        wolvesOnBears.setDominance(95);
        assertEquals("<gray> (<light_purple>+95.0%<gray>)", dominance.getDominanceString(wolves, bears),
                "The next kill pillages");
        assertEquals("", dominance.getDominanceString(wolves, clan("Foxes")), "Not enemies");
    }

    private Clan clan(String name, PlayerMock... members) {
        final Clan clan = new Clan(nextId++);
        clan.setName(name);
        for (PlayerMock member : members) {
            clan.getMembers().add(new ClanMember(member.getUniqueId(), ClanMember.MemberRank.MEMBER, member.getName()));
            // As the clan's join listener marks a player online
            member.setMetadata("clan", new FixedMetadataValue(harness.getPlugin(), clan.getId()));
        }
        manager.addObject(clan.getId(), clan);
        return clan;
    }

    private static void addMembers(Clan clan, int count) {
        for (int i = 0; i < count; i++) {
            clan.getMembers().add(new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.MEMBER, "M" + i));
        }
    }

    private static void claim(Chunk chunk, Clan clan) {
        chunk.getPersistentDataContainer().set(ClansNamespacedKeys.CLAN, PersistentDataType.LONG, clan.getId());
    }

    private void setRule(String path, Object value) {
        harness.getPlugin().getConfig("config").set(path, value);
        harness.getPlugin().getReloadables().forEach(Reloadable::reload);
    }

}
