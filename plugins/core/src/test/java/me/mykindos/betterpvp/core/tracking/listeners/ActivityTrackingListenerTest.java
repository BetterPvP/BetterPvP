package me.mykindos.betterpvp.core.tracking.listeners;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.tracking.ActivitySnapshot;
import me.mykindos.betterpvp.core.tracking.PlayerActivityService;
import me.mykindos.betterpvp.core.tracking.TestActivity;
import me.mykindos.betterpvp.core.tracking.repository.ActivitySnapshotRepository;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The activity tracking listener")
class ActivityTrackingListenerTest {

    private final PlayerActivityService service = TestActivity.service();
    private final ActivitySnapshotRepository repository = mock(ActivitySnapshotRepository.class);
    private final DamageLogManager damageLogs = mock(DamageLogManager.class);
    // A Core that isn't enabled runs its async tasks straight away
    private final ActivityTrackingListener listener = new ActivityTrackingListener(mock(Core.class), service,
            repository, damageLogs, FixedConfig.of(TestActivity.SETTINGS));
    private ServerMock server;
    private WorldMock main;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        main = server.addSimpleWorld(BPvPWorld.MAIN_WORLD_NAME);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("positions are sampled for players in the main world, except creative and spectating ones")
    void samples() {
        player(at(1, 1), GameMode.SURVIVAL);
        player(at(2, 2), GameMode.ADVENTURE);
        player(at(3, 3), GameMode.CREATIVE);
        player(at(4, 4), GameMode.SPECTATOR);
        final PlayerMock elsewhere = server.addPlayer();
        elsewhere.teleport(new Location(server.addSimpleWorld("arena"), 1, 64, 1));

        listener.samplePositions();

        assertEquals(2, service.getHeatAt(at(0, 0)));
        assertEquals(1, service.getCells().size());
    }

    @Test
    @DisplayName("a player hurting a player in the main world for enough damage heats where the victim stands")
    void combat() {
        final PlayerMock attacker = player(at(1, 1), GameMode.SURVIVAL);
        final PlayerMock victim = player(at(40, 1), GameMode.SURVIVAL);
        final Zombie zombie = main.spawn(at(1, 1), Zombie.class);

        listener.onDamage(hit(victim, attacker, 6));
        listener.onDamage(hit(victim, attacker, 4));
        listener.onDamage(hit(victim, zombie, 9));
        listener.onDamage(hit(zombie, attacker, 9));

        assertEquals(2, service.getHeatAt(victim.getLocation()));
        assertEquals(1, service.getCells().size());
    }

    @Test
    @DisplayName("a player killed by a player in the main world heats where they died, any other death doesn't")
    void kills() {
        final PlayerMock killer = player(at(1, 1), GameMode.SURVIVAL);
        final PlayerMock victim = player(at(70, 1), GameMode.SURVIVAL);
        final DamageLog byPlayer = mock(DamageLog.class);
        when(byPlayer.getDamager()).thenReturn(killer);
        when(damageLogs.getLastDamager(victim)).thenReturn(byPlayer);
        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(victim);

        listener.onKill(death);
        assertEquals(5, service.getHeatAt(victim.getLocation()));

        when(damageLogs.getLastDamager(victim)).thenReturn(null);
        listener.onKill(death);
        assertEquals(5, service.getHeatAt(victim.getLocation()));
    }

    @Test
    @DisplayName("each half minute heat decays and a snapshot counts who stands where, then it is saved")
    void decayAndPersist() {
        listener.persistSnapshot();
        verify(repository, never()).persist(any());

        player(at(1, 1), GameMode.SURVIVAL);
        player(at(2, 2), GameMode.CREATIVE);
        player(at(3, 3), GameMode.SPECTATOR);
        for (int i = 0; i < 4; i++) {
            service.recordPresence(at(0, 0));
        }

        listener.decayAndSnapshot();
        listener.persistSnapshot();

        final ActivitySnapshot snapshot = service.getSnapshot();
        assertEquals(2, snapshot.entries().getFirst().heatValue());
        assertEquals(2, snapshot.entries().getFirst().currentPlayers());
        verify(repository).persist(snapshot);
    }

    private Location at(int x, int z) {
        return new Location(main, x, 64, z);
    }

    private PlayerMock player(Location where, GameMode mode) {
        final PlayerMock player = server.addPlayer();
        player.teleport(where);
        player.setGameMode(mode);
        return player;
    }

    private DamageEvent hit(LivingEntity damagee, LivingEntity damager, double damage) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), damage, "Melee");
    }
}
