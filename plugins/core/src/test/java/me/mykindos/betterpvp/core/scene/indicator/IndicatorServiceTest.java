package me.mykindos.betterpvp.core.scene.indicator;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.scene.SceneObject;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Indicators ride their target or follow a place, are seen by the viewers chosen, and go when told")
class IndicatorServiceTest {

    private final World world = mock(World.class);
    private final List<Location> createdAt = new ArrayList<>();
    private final Entity body = mock(Entity.class);
    private final SceneObject object = mock(SceneObject.class);
    private final IndicatorStyle style = at -> {
        createdAt.add(at);
        return object;
    };
    private ServerMock server;
    private IndicatorService service;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        when(object.getEntity()).thenReturn(body);
        when(object.isMaterialized()).thenReturn(true);
        service = new IndicatorService(mock(Core.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an indicator on an entity starts above its head and rides it")
    void indicatorsRideTheirTarget() {
        final Entity target = target();

        final Indicator indicator = service.attach(target, style, 0.5);

        assertEquals(new Location(world, 1, 66, 1), createdAt.getFirst());
        verify(target).addPassenger(body);
        assertTrue(indicator.isActive());
    }

    @Test
    @DisplayName("detaching a target, or the target leaving, removes its indicators and no others")
    void detachingRemovesOnlyThatTargetsIndicators() {
        final Entity target = target();
        final Indicator riding = service.attach(target, style, 0);
        final Indicator fixed = service.attachAt(new Location(world, 0, 70, 0), style);

        service.detach(target);

        assertFalse(riding.isActive());
        assertTrue(fixed.isActive());
        verify(object).remove();

        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getLocation()).thenAnswer(invocation -> new Location(world, 0, 64, 0));
        final Indicator onPlayer = service.attach(player, style, 0);
        service.onQuit(new PlayerQuitEvent(player, (String) null));
        assertFalse(onPlayer.isActive());
    }

    @Test
    @DisplayName("a fixed indicator stays where it was placed, even if the location given is changed later")
    void fixedIndicatorsStayPut() {
        final Location place = new Location(world, 3, 70, 3);
        service.attachAt(place, style);
        place.setY(200);

        service.followTargets();

        verify(body).teleport(new Location(world, 3, 70, 3));
    }

    @Test
    @DisplayName("a following indicator moves to wherever its supplier points, while its body is loaded")
    void followingIndicatorsMove() {
        final Location[] where = {new Location(world, 0, 70, 0)};
        service.attachAt(() -> where[0], style);

        where[0] = new Location(world, 5, 71, 5);
        service.followTargets();
        verify(body).teleport(new Location(world, 5, 71, 5));

        when(object.isMaterialized()).thenReturn(false);
        where[0] = new Location(world, 9, 71, 9);
        service.followTargets();
        verify(body, never()).teleport(new Location(world, 9, 71, 9));
    }

    @Test
    @DisplayName("a removed indicator is removed once, and stops following")
    void removingIsOnce() {
        final Indicator indicator = service.attachAt(new Location(world, 0, 70, 0), style);

        indicator.remove();
        indicator.remove();
        service.followTargets();

        verify(object, times(1)).remove();
        verify(body, never()).teleport(any(Location.class));
    }

    @Test
    @DisplayName("viewers the filter rejects have it hidden, and get it shown again once the filter lets them")
    void visibilityFollowsTheFilter() {
        final PlayerMock allowed = server.addPlayer();
        final PlayerMock refused = server.addPlayer();
        final UUID[] blocked = {refused.getUniqueId()};
        final Indicator indicator = service.attachAt(new Location(world, 0, 70, 0), style);

        indicator.visibleTo(viewer -> !viewer.getUniqueId().equals(blocked[0]));
        assertFalse(refused.canSee(body));
        assertTrue(allowed.canSee(body));

        blocked[0] = null;
        service.refreshVisibility();
        assertTrue(refused.canSee(body));

        blocked[0] = refused.getUniqueId();
        service.refreshVisibility();
        service.onQuit(new PlayerQuitEvent(refused, (String) null));
        blocked[0] = null;
        service.refreshVisibility();
        assertFalse(refused.canSee(body));
    }

    private Entity target() {
        final Entity target = mock(Entity.class);
        when(target.getUniqueId()).thenReturn(UUID.randomUUID());
        when(target.getHeight()).thenReturn(1.5);
        when(target.getLocation()).thenAnswer(invocation -> new Location(world, 1, 64, 1));
        when(target.addPassenger(any())).thenReturn(true);
        return target;
    }
}
