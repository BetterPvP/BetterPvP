package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.writer.CampGrant;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.world.camp.resource.CampResources;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceChests;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceFixtures;
import me.mykindos.betterpvp.clans.world.camp.settler.CampTraits;
import me.mykindos.betterpvp.clans.world.camp.settler.CampWideTraits;
import me.mykindos.betterpvp.clans.world.camp.upgrade.RankLockbox;
import me.mykindos.betterpvp.clans.world.camp.upgrade.SalvageBin;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureType;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.crew.CrewRule;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CampRulesTest {

    private static final long CLAN = 42;
    private static final SiteKey SITE = SiteKey.of(Camps.SITE_ID, CLAN);

    private final Camp camp = new Camp();
    private final CampStore store = mock(CampStore.class);
    private final ResourceChests chests = mock(ResourceChests.class);
    private final CampConfig config = mock(CampConfig.class);
    private final ClanManager clanManager = mock(ClanManager.class);
    private final CampWideTraits campWide = mock(CampWideTraits.class);
    private CampResources resources;
    private CampPermissions permissions;
    private CampConstruction construction;

    @BeforeEach
    void setUp() {
        when(store.cached(CLAN)).thenReturn(Optional.of(camp));
        when(config.defaultPermissions()).thenReturn(Map.of(
                ClanMember.MemberRank.LEADER, EnumSet.allOf(ConstructionAction.class),
                ClanMember.MemberRank.RECRUIT, EnumSet.of(ConstructionAction.CLAIM)));
        resources = ResourceFixtures.campResources(store, chests, campWide);
        final ClanWriter writer = mock(ClanWriter.class);
        permissions = new CampPermissions(clanManager, store, config, writer);
        doAnswer(call -> {
            permissions.apply(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(writer).setCampPermission(anyLong(), any(CampGrant.class));
        construction = new CampConstruction(store, resources, permissions,
                ResourceFixtures.resourceOverflow(store, resources, config), mock(CrewRule.class), mock(SalvageBin.class),
                mock(ConstructionSites.class), mock(RankLockbox.class), mock(Camps.class));
    }

    @Test
    void aQuartermasterMakesRoomForMore() {
        when(chests.capacity(any())).thenReturn(250);
        assertEquals(250, resources.capacity(camp));

        when(campWide.best(any(), eq(CampTraits.QUARTERMASTER), anyString(), anyDouble())).thenReturn(0.10);
        assertEquals(275, resources.capacity(camp));
    }

    @Test
    void spendingAndRefundingMoveTheBalance() {
        camp.getResources().put("wood", 50);

        assertTrue(resources.canAfford(SITE, ResourceCost.of(Map.of("wood", 50))));
        assertFalse(resources.canAfford(SITE, ResourceCost.of(Map.of("wood", 51))));

        resources.spend(SITE, ResourceCost.of(Map.of("wood", 30)));
        assertEquals(20, camp.getResource("wood"));
        resources.refund(SITE, ResourceCost.of(Map.of("wood", 5, "iron", 2)));
        assertEquals(25, camp.getResource("wood"));
        assertEquals(2, camp.getResource("iron"));
        verify(store, atLeastOnce()).changed(CLAN);
    }

    @Test
    void aHigherTierWaitsForTheGreatHall() {
        final StructureType forge = type("forge", 2);

        assertTrue(construction.blocked(SITE, camp.getHolding(), forge, 0).isPresent(), "no hall at all");

        final PlacedStructure hall = new PlacedStructure(UUID.randomUUID(), CampConstruction.GREAT_HALL,
                new StructurePosition(), StructureCondition.ACTIVE);
        camp.getHolding().getStructures().add(hall);
        assertTrue(construction.blocked(SITE, camp.getHolding(), forge, 0).isPresent(), "a first-stage hall is tier 1");

        hall.setStage(1);
        assertTrue(construction.blocked(SITE, camp.getHolding(), forge, 0).isEmpty());
        assertTrue(construction.blocked(SITE, camp.getHolding(), type("storehouse", 1), 0).isEmpty(),
                "tier 1 never waits");
    }

    @Test
    void demolishingAChestDropsWhatNoLongerFitsLargestFirst() {
        camp.getResources().put("wood", 300);
        camp.getResources().put("stone", 100);
        when(chests.capacity(any())).thenReturn(250);

        construction.contents().forEach(contents -> contents.drop(SITE,
                new PlacedStructure(UUID.randomUUID(), "storehouse", new StructurePosition(), StructureCondition.ACTIVE),
                mock(Location.class)));

        assertEquals(150, camp.getResource("wood"), "150 over, all of it taken from the larger balance");
        assertEquals(100, camp.getResource("stone"));
    }

    @Test
    void ranksDoWhatTheDefaultsAllowUntilTheClanChangesIt() {
        final Player leader = member(ClanMember.MemberRank.LEADER);
        final Player recruit = member(ClanMember.MemberRank.RECRUIT);

        assertTrue(construction.allows(leader, SITE, ConstructionAction.DEMOLISH));
        assertTrue(construction.allows(recruit, SITE, ConstructionAction.CLAIM));
        assertFalse(construction.allows(recruit, SITE, ConstructionAction.BUILD));

        permissions.set(CLAN, ClanMember.MemberRank.RECRUIT, ConstructionAction.BUILD, true);
        assertTrue(construction.allows(recruit, SITE, ConstructionAction.BUILD));
        assertEquals(Set.of(ConstructionAction.CLAIM), config.defaultPermissions().get(ClanMember.MemberRank.RECRUIT),
                "changing a camp never touches the defaults");
    }

    @Test
    void outsidersMayDoNothing() {
        final Player stranger = mock(Player.class);
        when(stranger.getUniqueId()).thenReturn(UUID.randomUUID());
        final Clan clan = mock(Clan.class);
        when(clan.getMemberByUUID(any(UUID.class))).thenReturn(Optional.empty());
        when(clanManager.getClanById(CLAN)).thenReturn(Optional.of(clan));

        assertFalse(construction.allows(stranger, SITE, ConstructionAction.CLAIM));
    }

    @Test
    void alliesDoWhatTheAllyRowAllows() {
        final UUID allyId = UUID.randomUUID();
        final Player ally = mock(Player.class);
        when(ally.getUniqueId()).thenReturn(allyId);
        final ClanMember allyMember = mock(ClanMember.class);
        when(allyMember.getUuid()).thenReturn(allyId);
        final IClan allied = mock(IClan.class);
        when(allied.getMembers()).thenReturn(List.of(allyMember));
        final Clan owner = mock(Clan.class);
        when(owner.getMemberByUUID(any(UUID.class))).thenReturn(Optional.empty());
        when(owner.getAlliances()).thenReturn(List.of(new ClanAlliance(allied, false)));
        when(clanManager.getClanById(CLAN)).thenReturn(Optional.of(owner));
        when(config.defaultAllyActions()).thenReturn(Set.of());
        final Player stranger = mock(Player.class);
        when(stranger.getUniqueId()).thenReturn(UUID.randomUUID());

        assertFalse(construction.allows(ally, SITE, ConstructionAction.CLAIM));
        assertFalse(permissions.mayOpenContainers(ally, CLAN));

        permissions.setAlly(CLAN, ConstructionAction.CLAIM, true);
        permissions.setAllyContainers(CLAN, true);

        assertTrue(construction.allows(ally, SITE, ConstructionAction.CLAIM));
        assertTrue(permissions.mayOpenContainers(ally, CLAN));
        assertFalse(construction.allows(stranger, SITE, ConstructionAction.CLAIM), "only allies get the Ally row");
        assertFalse(permissions.mayOpenContainers(stranger, CLAN));
    }

    @Test
    void settlerActionsFollowTheRankAndLeaveOutsidersOut() {
        when(config.defaultSettlerPermissions()).thenReturn(Map.of(
                ClanMember.MemberRank.MEMBER, EnumSet.of(SettlerAction.ASSIGN)));
        final Player leader = member(ClanMember.MemberRank.LEADER);
        final Player member = member(ClanMember.MemberRank.MEMBER);
        final Player outsider = mock(Player.class);
        when(outsider.getUniqueId()).thenReturn(UUID.randomUUID());
        when(clanManager.getClanById(CLAN).orElseThrow().getMemberByUUID(outsider.getUniqueId()))
                .thenReturn(Optional.empty());

        assertTrue(permissions.allows(leader, CLAN, SettlerAction.DISMISS), "the leader may always do everything");
        assertTrue(permissions.allows(member, CLAN, SettlerAction.ASSIGN));
        assertFalse(permissions.allows(member, CLAN, SettlerAction.DISMISS));
        assertFalse(permissions.allows(outsider, CLAN, SettlerAction.ASSIGN));

        permissions.set(CLAN, ClanMember.MemberRank.MEMBER, SettlerAction.DISMISS, true);
        assertTrue(permissions.allows(member, CLAN, SettlerAction.DISMISS));
        assertTrue(camp.getSettlerPermissions().get(ClanMember.MemberRank.MEMBER).contains(SettlerAction.ASSIGN),
                "changing one keeps the defaults it was copied from");
    }

    @Test
    void aStoredGrantForAnActionThatIsGoneIsSkipped() {
        when(config.defaultSettlerPermissions()).thenReturn(Map.of());
        final Player member = member(ClanMember.MemberRank.MEMBER);

        permissions.applyAll(CLAN, List.of(
                new CampGrant(CampGrant.Scope.RANK_SETTLER, ClanMember.MemberRank.MEMBER, "PAY", true),
                new CampGrant(CampGrant.Scope.RANK_SETTLER, ClanMember.MemberRank.MEMBER, "HIRE", true)));

        assertTrue(permissions.allows(member, CLAN, SettlerAction.HIRE));
    }

    private Player member(ClanMember.MemberRank rank) {
        final UUID id = UUID.randomUUID();
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(id);
        final ClanMember member = mock(ClanMember.class);
        when(member.getRank()).thenReturn(rank);
        final Clan clan = clanManager.getClanById(CLAN).orElseGet(() -> {
            final Clan created = mock(Clan.class);
            when(clanManager.getClanById(CLAN)).thenReturn(Optional.of(created));
            return created;
        });
        when(clan.getMemberByUUID(id)).thenReturn(Optional.of(member));
        return player;
    }

    private static StructureType type(String id, int tier) {
        final StructureType type = mock(StructureType.class);
        when(type.getId()).thenReturn(id);
        when(type.getTier()).thenReturn(tier);
        return type;
    }
}
