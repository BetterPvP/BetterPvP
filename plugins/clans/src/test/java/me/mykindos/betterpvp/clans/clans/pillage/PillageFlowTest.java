package me.mykindos.betterpvp.clans.clans.pillage;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandedElsewhereEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberJoinClanEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberLeaveClanEvent;
import me.mykindos.betterpvp.clans.clans.insurance.Insurance;
import me.mykindos.betterpvp.clans.clans.insurance.InsuranceType;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageEndEvent;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageStartEvent;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessage;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.delayedactions.events.ClanCoreTeleportEvent;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A pillage from start to end on a network of one server: the spoils and points it moves, the enmity and protection it
 * leaves, and what a pillage allows and stops while it runs.
 */
class PillageFlowTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanManager manager;
    private World world;
    private PlayerMock raider;
    private PlayerMock defender;
    private Clan wolves;
    private Clan bears;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot(ClansHarness.builder().service(RoleGate.class, new RoleGate(ServerRole.ALL)),
                PillageFeature.class);
        manager = harness.getComponent().clanManager();
        world = harness.getServer().addSimpleWorld("world");
        raider = harness.join("Raider");
        defender = harness.join("Defender");
        wolves = clan(1, "Wolves", raider);
        bears = clan(2, "Bears", defender);
        wolves.getEnemies().add(new ClanEnemy(bears, 100));
        bears.getEnemies().add(new ClanEnemy(wolves, 0));
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aStartedPillageEndsTheEnmityAndMovesHalfTheBankAndThePoints() {
        bears.setBalance(300);
        bears.saveProperty(ClanProperty.POINTS.name(), 5);

        final Pillage pillage = start();

        assertTrue(manager.getPillageHandler().isPillaging(wolves, bears));
        assertTrue(wolves.getEnemies().isEmpty());
        assertTrue(bears.getEnemies().isEmpty());
        harness.await(() -> wolves.getBalance() == 150);
        assertEquals(150, bears.getBalance());
        assertEquals(1, wolves.getPoints(), "Even squads give the least");
        assertEquals(4, bears.getPoints());
        assertTrue(bears.getNoDominanceCooldown() > System.currentTimeMillis() + 3 * 3_600_000L,
                "Protected from dominance for the configured hours");
        verify(harness.getServices().offlineMessagesHandler()).sendOfflineMessage(eq(defender.getUniqueId()),
                eq(OfflineMessage.Action.CLAN_PILLAGE), anyString(), any(Object[].class));
        assertTrue(pillage.getSiegedBar().viewers().iterator().hasNext(), "The pillaged clan sees its bar");
    }

    @Test
    void twoKillsInOneTickStartThePillageOnce() {
        final List<PillageStartEvent> started = new ArrayList<>();
        // A mock listener, so no listener class of the tests sits in the pillage package
        harness.getServer().getPluginManager().registerEvent(PillageStartEvent.class, mock(Listener.class),
                EventPriority.MONITOR, (listener, event) -> {
                    // Every custom event shares one handler list
                    if (event instanceof PillageStartEvent start) {
                        started.add(start);
                    }
                },
                harness.getPlugin());

        harness.getComponent().clanDominance().applyDominance(bears, wolves);
        harness.getComponent().clanDominance().applyDominance(bears, wolves);
        harness.tick();
        harness.tick();

        assertEquals(1, started.size(), "Half the bank is taken once");
    }

    @Test
    void anEmptyBankLosesNothingAndPointsNeverGoNegative() {
        start();

        assertEquals(0, bears.getBalance());
        assertEquals(0, wolves.getBalance());
        assertEquals(0, bears.getPoints());
    }

    @Test
    void aPillageEndsForEveryServerAndOnlyTheOneHoldingTheWorldRestoresBlocks() {
        final Pillage pillage = start();
        bears.getInsurance().add(new Insurance(1, Material.STONE, "minecraft:stone", InsuranceType.BREAK,
                new Location(world, 1, 64, 1)));
        bears.getInsurance().add(new Insurance(2, Material.DIRT, "minecraft:dirt", InsuranceType.BREAK,
                new Location(world, 2, 64, 2)));

        new PillageEndEvent(pillage).callEvent();
        assertFalse(manager.getPillageHandler().isPillaging(wolves, bears));
        assertEquals(2, bears.getInsurance().size(), "Restored only after a delay");

        harness.getServer().getScheduler().performTicks(20 * 60 * 2L);
        assertTrue(bears.getInsurance().isEmpty());
        assertEquals(List.of(2L, 1L), manager.getInsuranceQueue().stream().map(Insurance::getTime).toList(),
                "Newest first");
    }

    @Test
    void aClanWithoutInsuranceHereHasNothingToRestore() {
        final Pillage pillage = start();

        new PillageEndEvent(pillage).callEvent();
        harness.getServer().getScheduler().performTicks(20 * 60 * 2L);

        assertTrue(manager.getInsuranceQueue().isEmpty());
    }

    @Test
    void aDefenderKillingARaiderShortensThePillageWhenConfigured() {
        final Pillage pillage = start();
        final long finish = pillage.getPillageFinishTime();
        setRule("clans.pillage.timeRemovedOnKill", 30);
        lastDamagedBy(raider, defender);

        raider.setHealth(0);

        assertEquals(finish - 30_000, pillage.getPillageFinishTime());
    }

    @Test
    void aKillShortensNothingByDefault() {
        final Pillage pillage = start();
        final long finish = pillage.getPillageFinishTime();
        lastDamagedBy(raider, defender);

        raider.setHealth(0);

        assertEquals(finish, pillage.getPillageFinishTime());
    }

    @Test
    void aPillagedClanCannotTeleportToADestroyedCore() {
        start();
        bears.getCore().setHealth(0);

        final ClanCoreTeleportEvent destroyed = new ClanCoreTeleportEvent(defender, () -> {
        });
        destroyed.callEvent();
        assertTrue(destroyed.isCancelled());

        final ClanCoreTeleportEvent raiders = new ClanCoreTeleportEvent(raider, () -> {
        });
        raiders.callEvent();
        assertFalse(raiders.isCancelled(), "The raiders' own clan isn't pillaged");
    }

    @Test
    void aPlayerWhoJoinsAClanUnderSiegeSeesItsBarUntilLeaving() {
        final Pillage pillage = start();
        final PlayerMock recruit = harness.join("Recruit");

        new MemberJoinClanEvent(recruit, bears).callEvent();
        assertTrue(viewers(pillage.getSiegedBar()).contains(recruit));

        new MemberLeaveClanEvent(recruit, bears).callEvent();
        assertFalse(viewers(pillage.getSiegedBar()).contains(recruit));
    }

    @Test
    void aRaidingClanThatDisbandsEndsItsPillagesHereOrElsewhere() {
        final Pillage here = start();
        new ClanDisbandEvent(raider, wolves).callEvent();
        assertTrue(here.getPillageFinishTime() <= System.currentTimeMillis());

        here.setPillageFinishTime(System.currentTimeMillis() + 600_000);
        new ClanDisbandedElsewhereEvent(wolves).callEvent();
        assertTrue(here.getPillageFinishTime() <= System.currentTimeMillis());
    }

    @Test
    void theBarsShowTheTimeLeftAsAShareOfThePillage() {
        final Pillage pillage = new Pillage(wolves, bears);
        final long now = System.currentTimeMillis();
        pillage.setPillageStartTime(now - 300_000);
        pillage.setPillageFinishTime(now + 300_000);
        pillage.setAbsolutionFinishTime(now + 300_000);

        pillage.updateBossBar();

        assertEquals(0.5f, pillage.getSiegedBar().progress(), 0.01f);
        assertEquals(0.5f, pillage.getSiegingBar().progress(), 0.01f);
        assertTrue(mentions(pillage.getSiegedBar().name(), "Wolves"));
        assertTrue(mentions(pillage.getSiegingBar().name(), "Bears"));

        pillage.setPillageFinishTime(now - 1);
        pillage.getSiegedBar().progress(0.9f);
        pillage.updateBossBar();
        assertEquals(0.9f, pillage.getSiegedBar().progress(), "A finished pillage's bar is left alone");
    }

    @Test
    void raidersCannotDropLootFromAContainerOnTheLandTheyPillage() {
        start();
        world.getChunkAt(0, 0).getPersistentDataContainer().set(ClansNamespacedKeys.CLAN, PersistentDataType.LONG, 2L);
        raider.teleport(new Location(world, 1, 64, 1));
        raider.openInventory(harness.getServer().createInventory(null, 27));

        final PlayerDropItemEvent drop = new PlayerDropItemEvent(raider,
                world.dropItem(raider.getLocation(), new ItemStack(Material.DIAMOND)));
        drop.callEvent();

        assertTrue(drop.isCancelled());
    }

    private Pillage start() {
        final Pillage pillage = new Pillage(wolves, bears);
        final long now = System.currentTimeMillis();
        pillage.setPillageStartTime(now);
        pillage.setPillageFinishTime(now + 600_000);
        pillage.setAbsolutionFinishTime(now + 600_000);
        new PillageStartEvent(pillage).callEvent();
        harness.tick();
        return pillage;
    }

    private Clan clan(long id, String name, PlayerMock member) {
        final Clan clan = new Clan(id);
        clan.setName(name);
        clan.getMembers().add(new ClanMember(member.getUniqueId(), ClanMember.MemberRank.LEADER, member.getName()));
        member.setMetadata("clan", new FixedMetadataValue(harness.getPlugin(), id));
        manager.addObject(id, clan);
        return clan;
    }

    private void lastDamagedBy(PlayerMock victim, PlayerMock killer) {
        final DamageLogManager damageLogs = harness.getServices().damageLogManager();
        when(damageLogs.getLastDamager(victim)).thenReturn(
                new DamageLog(killer, mock(DamageCause.class), 5, new String[0]));
    }

    /** Whether {@code text} is in the component, its children or its translation arguments. */
    private static boolean mentions(Component component, String text) {
        if (component instanceof TextComponent plain && plain.content().contains(text)) {
            return true;
        }
        if (component instanceof TranslatableComponent translatable && translatable.arguments().stream()
                .map(TranslationArgument::asComponent).anyMatch(argument -> mentions(argument, text))) {
            return true;
        }
        return component.children().stream().anyMatch(child -> mentions(child, text));
    }

    private static List<Object> viewers(BossBar bar) {
        final List<Object> viewers = new ArrayList<>();
        bar.viewers().forEach(viewers::add);
        return viewers;
    }

    private void setRule(String path, Object value) {
        harness.getPlugin().getConfig("config").set(path, value);
        harness.getPlugin().getReloadables().forEach(Reloadable::reload);
    }

}
