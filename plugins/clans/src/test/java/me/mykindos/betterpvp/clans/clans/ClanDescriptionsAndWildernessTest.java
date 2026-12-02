package me.mykindos.betterpvp.clans.clans;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How a clan reads to a player, its tooltip and its lists of allies and members, and where a player standing in
 * someone's land is sent to reach the wilderness.
 */
class ClanDescriptionsAndWildernessTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanManager manager;
    private ClanClaimRules claims;
    private ClanDescriptions descriptions;
    private World world;
    private long nextId = 1;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        manager = harness.getComponent().clanManager();
        claims = harness.getComponent().clanClaimRules();
        descriptions = harness.getComponent().clanDescriptions();
        world = harness.getServer().addSimpleWorld("world");
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void alliesAreListedInTheViewersRelationColours() {
        final PlayerMock viewer = harness.join("Viewer");
        final Clan wolves = clan("Wolves", viewer);
        final Clan bears = clan("Bears");
        final Clan crows = clan("Crows");
        final Clan foxes = clan("Foxes");
        wolves.getAlliances().add(new ClanAlliance(bears, false));
        bears.getAlliances().add(new ClanAlliance(wolves, false));
        foxes.getAlliances().add(new ClanAlliance(crows, false));
        foxes.getAlliances().add(new ClanAlliance(wolves, false));

        assertEquals(ClanRelation.SELF.getPrimaryMiniColor() + "Wolves", descriptions.getAllianceList(viewer, bears));
        assertEquals(ClanRelation.NEUTRAL.getPrimaryMiniColor() + "Crows<gray>, "
                        + ClanRelation.SELF.getPrimaryMiniColor() + "Wolves",
                descriptions.getAllianceList(viewer, foxes));
        assertEquals("", descriptions.getAllianceList(viewer, crows), "No allies");
    }

    @Test
    void membersAreListedWithRankOnlineStatusAndAnUnspoofableName() {
        final PlayerMock online = harness.join("Alex");
        final Clan wolves = clan("Wolves", online);
        wolves.getMembers().add(new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.ADMIN, "Sam"));

        assertEquals("<yellow><yellow>M.<green>A‌lex<gray>, <yellow><yellow>A.<red>S‌am",
                descriptions.getMembersList(wolves));
        assertEquals("", descriptions.getMembersList(clan("Empty")));
    }

    @Test
    void theTooltipNamesTheClanItsLandAgainstItsCapItsAlliesAndMembers() {
        final PlayerMock viewer = harness.join("Viewer");
        final Clan wolves = clan("Wolves", viewer);
        wolves.getTerritory().add(new ClanTerritory("world/ 0/ 0"));
        final Clan bears = clan("Bears");
        wolves.getAlliances().add(new ClanAlliance(bears, false));

        final String tooltip = PlainTextComponentSerializer.plainText()
                .serialize(descriptions.getClanTooltip(viewer, wolves));

        assertTrue(tooltip.startsWith("Wolves Information"), tooltip);
        assertTrue(tooltip.contains(" Territory: 1/" + claims.getMaximumClaimsForClan(wolves)), tooltip);
        assertTrue(tooltip.contains(" Allies: Bears"), tooltip);
        assertTrue(tooltip.contains(" Members: M.V‌iewer"), tooltip);
    }

    @Test
    void aPlayerInAClaimIsSentToTheNearestUnclaimedChunkInsideTheBorder() {
        final Clan wolves = clan("Wolves");
        claim(world.getChunkAt(0, 0), wolves);
        final PlayerMock player = harness.join("Stuck");
        player.teleport(new Location(world, 8, 64, 8));

        final Optional<Location> wilderness = claims.closestWilderness(player);

        assertTrue(wilderness.isPresent());
        final Chunk landed = wilderness.get().getChunk();
        assertNotEquals(world.getChunkAt(0, 0), landed, "Not the claimed chunk it started in");
        assertTrue(manager.getClanByChunk(landed).isEmpty(), "Unclaimed");
        assertTrue(world.getWorldBorder().isInside(wilderness.get()), "Inside the border");
        assertEquals(0.5, wilderness.get().getX() - wilderness.get().getBlockX(), 1.0E-9, "Centred on its block");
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

    private static void claim(Chunk chunk, Clan clan) {
        chunk.getPersistentDataContainer().set(ClansNamespacedKeys.CLAN, PersistentDataType.LONG, clan.getId());
    }
}
