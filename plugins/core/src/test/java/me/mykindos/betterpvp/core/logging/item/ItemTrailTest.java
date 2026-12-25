package me.mykindos.betterpvp.core.logging.item;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDItem;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Recording a step of the item trail")
class ItemTrailTest {

    // A Location holds its world weakly, so the world is kept here or it can be collected mid-test
    private static final World WORLD = mock(World.class);

    private final ItemRegistry registry = mock(ItemRegistry.class);
    private final UUID item = UUID.randomUUID();
    private Realm originalRealm;
    private RecordedItemTrail recorded;

    @BeforeEach
    void setUp() {
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(3, new Server(1, "camp-1"), new Season(1, "test", LocalDate.now())));
        when(WORLD.getName()).thenReturn("world");
        recorded = new RecordedItemTrail(registry);
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
    }

    @Test
    @DisplayName("names the item, who took the step, who it was done to, where and what, on this server and realm")
    void aStepCarriesEverythingItWasGiven() {
        final Player alice = player();
        final Player bob = player();

        recorded.trail().step(ItemAction.DEATH_PLAYER, new UUIDItem(item, "champions", "wind_blade"))
                .by(alice).to(bob).at(new Location(WORLD, 10.7, 64.2, -3.5)).container("CHEST").detail("Carol")
                .record();

        final ItemEvent step = recorded.steps().getFirst();
        assertEquals(item, step.getItem());
        assertEquals("champions:wind_blade", step.getItemKey());
        assertEquals(ItemAction.DEATH_PLAYER, step.getAction());
        assertEquals(alice.getUniqueId(), step.getPlayer());
        assertEquals(bob.getUniqueId(), step.getOtherPlayer());
        assertEquals(List.of("world", 10, 64, -4), List.of(step.getWorld(), step.getX(), step.getY(), step.getZ()));
        assertEquals("CHEST", step.getContainerType());
        assertEquals("Carol", step.getDetail());
        assertEquals(3, step.getRealm());
        assertEquals("camp-1", step.getServer());
    }

    @Test
    @DisplayName("a mob picking an item up leaves who took it empty, and an unknown place stays empty")
    void aMobIsNotAPlayer() {
        recorded.trail().step(ItemAction.PICKUP, new UUIDItem(item, "core", "sword")).by(mock(Zombie.class))
                .at(null).record();

        final ItemEvent step = recorded.steps().getFirst();
        assertNull(step.getPlayer());
        assertNull(step.getWorld());
        assertNull(step.getX());
    }

    @Test
    @DisplayName("an item instance is named by its key in the registry, and one with no id or key is refused")
    void anItemInstanceNeedsAnIdAndAKey() {
        final BaseItem base = mock(BaseItem.class);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getBaseItem()).thenReturn(base);
        when(instance.getComponent(UUIDProperty.class)).thenReturn(Optional.of(new UUIDProperty(item)));
        when(registry.getKey(base)).thenReturn(new NamespacedKey("core", "sword"));

        recorded.trail().step(ItemAction.SELL, instance).record();
        assertEquals("core:sword", recorded.steps().getFirst().getItemKey());

        when(registry.getKey(base)).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> recorded.trail().step(ItemAction.SELL, instance));
        when(instance.getComponent(UUIDProperty.class)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> recorded.trail().step(ItemAction.SELL, instance));
    }

    @Test
    @DisplayName("steps are stored together on the next flush, and a step never recorded is not stored")
    void stepsAreStoredOnFlush() {
        final List<List<ItemEvent>> batches = new ArrayList<>();
        final ItemTrail trail = new ItemTrail(new ItemEventRepository(null, null) {
            @Override
            public void insert(List<ItemEvent> events) {
                batches.add(events);
            }
        }, registry);
        final UUIDItem sword = new UUIDItem(item, "core", "sword");

        trail.step(ItemAction.LOGIN, sword).record();
        trail.step(ItemAction.LOGOUT, sword).record();
        trail.step(ItemAction.DROP, sword);
        trail.flush();
        trail.flush();

        assertEquals(1, batches.size(), "an empty queue stores nothing");
        assertEquals(List.of(ItemAction.LOGIN, ItemAction.LOGOUT),
                batches.getFirst().stream().map(ItemEvent::getAction).toList());
    }

    @Test
    @DisplayName("a batch the database refuses is dropped, not retried forever")
    void aRefusedBatchIsDropped() {
        final List<Integer> attempts = new ArrayList<>();
        final ItemTrail trail = new ItemTrail(new ItemEventRepository(null, null) {
            @Override
            public void insert(List<ItemEvent> events) {
                attempts.add(events.size());
                throw new IllegalStateException("the database is down");
            }
        }, registry);

        trail.step(ItemAction.DROP, new UUIDItem(item, "core", "sword")).record();
        trail.flush();
        trail.flush();

        assertEquals(List.of(1), attempts);
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        return player;
    }
}
