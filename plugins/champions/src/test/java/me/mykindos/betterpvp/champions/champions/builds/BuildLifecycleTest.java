package me.mykindos.betterpvp.champions.champions.builds;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.builds.repository.BuildRepository;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A player's builds while they join and quit")
class BuildLifecycleTest {

    private final UUID id = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private final Champions champions = mock(Champions.class);
    private final BuildRepository repository = mock(BuildRepository.class);
    private final PlayerDataFlushes flushes = PlayerDataFlushesFixture.create();
    private final BuildManager buildManager = buildManager();
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(id);
        when(champions.isEnabled()).thenReturn(true);
        when(repository.update(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(repository.activate(any())).thenReturn(CompletableFuture.completedFuture(null));
        // Scheduled tasks never run on their own, so a delayed save stays pending until something flushes it
        final BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTaskLater(eq(champions), any(Runnable.class), anyLong())).thenReturn(mock(BukkitTask.class));
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("the flush the next server waits for saves an edit still waiting, and completes once it has landed")
    void theHandoffFlushWaitsForWaitingEdits() {
        final RoleBuild build = new RoleBuild(7, id, Role.KNIGHT, 1);
        build.setName("Edited");
        final CompletableFuture<Void> saving = new CompletableFuture<>();
        when(repository.update(build)).thenReturn(saving);

        buildManager.saveSoon(build);
        final CompletableFuture<Void> flushed = flushes.flush(id);

        verify(repository).update(build);
        assertFalse(flushed.isDone());
        saving.complete(null);
        assertTrue(flushed.isDone());
    }

    @Test
    @DisplayName("a build save that fails is tried again by the next flush")
    void aFailedSaveWaitsForTheNextFlush() {
        final RoleBuild build = new RoleBuild(7, id, Role.KNIGHT, 1);
        when(repository.update(build))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("db down")))
                .thenReturn(CompletableFuture.completedFuture(null));

        buildManager.saveSoon(build);
        assertTrue(flushes.flush(id).isCompletedExceptionally());
        flushes.flush(id).join();

        verify(repository, times(2)).update(build);
    }

    @Test
    @DisplayName("builds that finish loading after the player quit are dropped")
    void buildsThatFinishLoadingAfterThePlayerQuitAreDropped() throws InterruptedException {
        final CountDownLatch reading = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        doAnswer(invocation -> {
            reading.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
            return null;
        }).when(repository).loadBuilds(any());

        final Thread join = new Thread(() -> buildManager.loadBuilds(player));
        join.start();
        // The quit lands while the load is still reading the database
        assertTrue(reading.await(5, TimeUnit.SECONDS));
        buildManager.unload(id.toString());
        release.countDown();
        join.join(5000);

        assertFalse(join.isAlive(), "The load did not finish");
        assertTrue(buildManager.getObject(id.toString()).isEmpty());
    }

    @SuppressWarnings("unchecked")
    private BuildManager buildManager() {
        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(search.online(player)).thenReturn(mock(Client.class));
        final ClientManager clientManager = mock(ClientManager.class);
        when(clientManager.search()).thenReturn(search);
        return new BuildManager(clientManager, repository, champions, mock(ChampionsSkillManager.class), flushes);
    }

}
