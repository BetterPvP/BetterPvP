package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandedElsewhereEvent;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.world.site.Admission;
import me.mykindos.betterpvp.core.world.site.Party;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstanceDormantEvent;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("What the site framework is told about a clan's camp")
class CampsTest {

    private static final long OWNER = 7L;
    private static final long ALLY = 8L;

    private final UUID member = UUID.randomUUID();
    private final UUID allyMember = UUID.randomUUID();
    private final UUID outsider = UUID.randomUUID();

    private ClanManager clanManager;
    private CampStore store;
    private SiteInstances instances;
    private CampDepartures departures;
    private Camps camps;

    @BeforeEach
    void setUp() {
        final Clan ally = clan(ALLY, allyMember);
        final Clan owner = clan(OWNER, member);
        final List<ClanAlliance> alliances = List.of(alliance(ally));
        when(owner.getAlliances()).thenReturn(alliances);

        clanManager = mock(ClanManager.class);
        when(clanManager.getClanById(any())).thenReturn(Optional.empty());
        when(clanManager.getClanById(OWNER)).thenReturn(Optional.of(owner));
        when(clanManager.getClanById(ALLY)).thenReturn(Optional.of(ally));

        store = mock(CampStore.class);
        when(store.cached(anyLong())).thenReturn(Optional.empty());

        instances = mock(SiteInstances.class);
        departures = mock(CampDepartures.class);
        when(departures.clear(any())).thenReturn(CompletableFuture.completedFuture(null));
        camps = new Camps(clanManager, store, instances, new SiteOwners(), defaultServerConfig(),
                mock(CampPermissions.class), departures);
    }

    @SuppressWarnings("unchecked")
    static TypedConfig<CampServerConfig> defaultServerConfig() {
        final TypedConfig<CampServerConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(CampServerConfig.read(new ExtendedYamlConfiguration()));
        return config;
    }

    private Clan clan(long id, UUID... members) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(id);

        final List<ClanMember> roster = new ArrayList<>();
        for (UUID uuid : members) {
            final ClanMember clanMember = mock(ClanMember.class);
            when(clanMember.getUuid()).thenReturn(uuid);
            roster.add(clanMember);
        }

        when(clan.getMembers()).thenReturn(roster);
        when(clan.getAlliances()).thenReturn(List.of());
        return clan;
    }

    private ClanAlliance alliance(Clan clan) {
        final ClanAlliance alliance = mock(ClanAlliance.class);
        when(alliance.getClan()).thenReturn(clan);
        return alliance;
    }

    private boolean admits(UUID... party) {
        final Admission rule = Admission.byName("clan");
        assertNotNull(rule, "registering the rule is what makes a camp reachable at all");
        return rule.admits(Camps.keyFor(OWNER), Set.of(), Party.of(party[0], Set.of(party)));
    }

    @Test
    @DisplayName("a camp is named by its clan")
    void aCampIsNamedByItsClan() {
        assertEquals(SiteKey.of("camp", OWNER), Camps.keyFor(OWNER));
    }

    @Test
    @DisplayName("a member of the clan is let in")
    void aMemberIsLetIn() {
        assertTrue(admits(member));
    }

    @Test
    @DisplayName("an ally brought along is let in, so a captain can sail home with one")
    void anAllyIsLetIn() {
        assertTrue(admits(member, allyMember));
    }

    @Test
    @DisplayName("a crew carrying anybody else is turned away as one")
    void anOutsiderTurnsTheWholeCrewAway() {
        assertFalse(admits(member, outsider));
    }

    @Test
    @DisplayName("a camp whose clan no longer exists lets nobody in")
    void aCampWithNoClanLetsNobodyIn() {
        final Admission rule = Admission.byName("clan");
        assertNotNull(rule);
        assertFalse(rule.admits(SiteKey.of("camp", 999L), Set.of(), Party.solo(member)));
    }

    @Test
    @DisplayName("a player with no clan has no camp")
    void aPlayerWithNoClanHasNoCamp() {
        final Player player = mock(Player.class);
        when(clanManager.getClanByPlayer(player)).thenReturn(Optional.empty());

        assertEquals(OptionalLong.empty(), camps.ownerOf(player));
    }

    @Test
    @DisplayName("a player's camp is their clan's")
    void aPlayersCampIsTheirClans() {
        final Player player = mock(Player.class);
        final Optional<Clan> owner = clanManager.getClanById(OWNER);
        when(clanManager.getClanByPlayer(player)).thenReturn(owner);

        assertEquals(OptionalLong.of(OWNER), camps.ownerOf(player));
    }

    @Test
    @DisplayName("a camp whose record has not been read chooses nothing, rather than the default")
    void anUnreadRecordChoosesNothing() {
        assertTrue(camps.templateFor(Camps.keyFor(OWNER)).isEmpty(),
                "answering here would rebuild a camp from the wrong template");
    }

    @Test
    @DisplayName("a camp built to a skin is built from that skin's template")
    void aSkinNamesTheTemplate() {
        final Camp shore = new Camp();
        shore.setSkin("shore");
        when(store.cached(OWNER)).thenReturn(Optional.of(shore));

        assertEquals(Optional.of("templates/camps/shore"), camps.templateFor(Camps.keyFor(OWNER)));
    }

    @Test
    @DisplayName("a camp with no skin chosen takes whatever the site is configured with")
    void noSkinLeavesTheSiteDefault() {
        when(store.cached(OWNER)).thenReturn(Optional.of(new Camp()));

        assertTrue(camps.templateFor(Camps.keyFor(OWNER)).isEmpty());
    }

    @Test
    @DisplayName("a camp world waits for its record, so what fills the world has something to read")
    void openingWaitsForTheRecord() {
        final CompletableFuture<Camp> read = new CompletableFuture<>();
        when(store.load(OWNER)).thenReturn(read);

        final CompletableFuture<Void> prepared = camps.prepare(Camps.keyFor(OWNER));
        verify(store).load(OWNER);
        assertFalse(prepared.isDone(), "the world would open before the record arrived");

        read.complete(new Camp());
        assertTrue(prepared.isDone());
    }

    @Test
    @DisplayName("a world is a clan's camp only if it was opened for that clan's camp")
    void aWorldIsTheCampItWasOpenedFor() {
        final World camp = world("camp-7");
        final World island = world("island-1");
        final World wild = world("world");
        when(instances.byWorld("camp-7")).thenReturn(Optional.of(instance(Camps.keyFor(OWNER))));
        when(instances.byWorld("island-1")).thenReturn(Optional.of(instance(SiteKey.of("island", 1L))));
        when(instances.byWorld("world")).thenReturn(Optional.empty());

        assertEquals(OptionalLong.of(OWNER), camps.clanOf(camp));
        assertEquals(OptionalLong.empty(), camps.clanOf(island));
        assertEquals(OptionalLong.empty(), camps.clanOf(wild));
    }

    @Test
    @DisplayName("only the owning clan's members count as members of a camp")
    void onlyTheOwningClansMembersAreMembers() {
        final World camp = world("camp-7");
        when(instances.byWorld("camp-7")).thenReturn(Optional.of(instance(Camps.keyFor(OWNER))));
        final Player own = mock(Player.class);
        final Player ally = mock(Player.class);
        final Player loner = mock(Player.class);
        final Optional<Clan> owner = clanManager.getClanById(OWNER);
        final Optional<Clan> allied = clanManager.getClanById(ALLY);
        when(clanManager.getClanByPlayer(own)).thenReturn(owner);
        when(clanManager.getClanByPlayer(ally)).thenReturn(allied);
        when(clanManager.getClanByPlayer(loner)).thenReturn(Optional.empty());

        assertTrue(camps.isMember(own, camp));
        assertFalse(camps.isMember(ally, camp), "Allies may visit, but the camp isn't theirs");
        assertFalse(camps.isMember(loner, camp));
        assertFalse(camps.isMember(own, world("world")));
    }

    @Test
    @DisplayName("a disbanded clan's camp record and open worlds go with it, here or elsewhere")
    void aDisbandedClansCampGoesWithIt() {
        final Clan owner = clanManager.getClanById(OWNER).orElseThrow();
        final SiteInstance open = instance(Camps.keyFor(OWNER));
        when(instances.forKey(Camps.keyFor(OWNER))).thenReturn(List.of(open));
        when(instances.release(open.getId(), true)).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("busy")));

        camps.onDisband(new ClanDisbandEvent(mock(Player.class), owner));
        camps.onDisbandedElsewhere(new ClanDisbandedElsewhereEvent(owner));

        verify(store, times(2)).delete(OWNER);
        verify(instances, times(2)).release(open.getId(), true);
    }

    @Test
    @DisplayName("a disbanded clan's camp world stays open until everyone inside has left")
    void theWorldWaitsForThoseInside() {
        final Clan owner = clanManager.getClanById(OWNER).orElseThrow();
        final SiteInstance open = instance(Camps.keyFor(OWNER));
        final CompletableFuture<Void> leaving = new CompletableFuture<>();
        when(instances.forKey(Camps.keyFor(OWNER))).thenReturn(List.of(open));
        when(instances.release(open.getId(), true)).thenReturn(CompletableFuture.completedFuture(null));
        when(departures.clear(open)).thenReturn(leaving);

        camps.onDisband(new ClanDisbandEvent(mock(Player.class), owner));
        verify(instances, never()).release(open.getId(), true);

        leaving.complete(null);
        verify(instances).release(open.getId(), true);
    }

    @Test
    @DisplayName("a camp is written down when its world closes and on every periodic pass")
    void aCampIsWrittenWhenItsWorldClosesAndPeriodically() {
        camps.onDormant(new SiteInstanceDormantEvent(instance(Camps.keyFor(OWNER))));
        camps.onDormant(new SiteInstanceDormantEvent(instance(SiteKey.of("island", 1L))));
        camps.saveChanged();

        verify(store).save(OWNER);
        verify(store, never()).save(1L);
        verify(store).flush();
    }

    private static World world(String name) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        return world;
    }

    private static SiteInstance instance(SiteKey key) {
        return new SiteInstance(UUID.randomUUID(), key, key.getSiteId() + "-" + key.getOwnerId(), SiteInstance.State.READY);
    }
}
