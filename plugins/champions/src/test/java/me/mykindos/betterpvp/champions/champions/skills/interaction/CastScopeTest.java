package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Cast scope")
class CastScopeTest {

    private static final Object ECHO = "echo";

    private final Player alice = player();
    private final Player bob = player();
    private final Skill fissure = mock(Skill.class);
    private final Skill other = mock(Skill.class);

    @Test
    @DisplayName("a mark holds for the one player's cast of the one skill, while it runs")
    void marksTheCast() {
        final List<Boolean> seen = new ArrayList<>();
        CastScope.run(alice, fissure, ECHO, () -> {
            seen.add(CastScope.isMarked(alice, fissure, ECHO));
            seen.add(CastScope.isMarked(bob, fissure, ECHO));
            seen.add(CastScope.isMarked(alice, other, ECHO));
            seen.add(CastScope.isMarked(alice, fissure, "other"));
        });
        assertEquals(List.of(true, false, false, false), seen);
        assertFalse(CastScope.isMarked(alice, fissure, ECHO));
    }

    @Test
    @DisplayName("work carried from a marked cast runs marked later, and leaves no mark behind")
    void carriesIntoLaterWork() {
        final List<Runnable> later = new ArrayList<>();
        final List<Boolean> seen = new ArrayList<>();
        later.add(CastScope.carry(() -> seen.add(CastScope.isMarked(alice, fissure, ECHO))));
        CastScope.run(alice, fissure, ECHO,
                () -> later.add(CastScope.carry(() -> seen.add(CastScope.isMarked(alice, fissure, ECHO)))));

        later.forEach(Runnable::run);
        assertEquals(List.of(false, true), seen);
        assertFalse(CastScope.isMarked(alice, fissure, ECHO));
    }

    @Test
    @DisplayName("marks nest, and the outer ones come back after an inner run")
    void nests() {
        CastScope.run(alice, fissure, ECHO, () -> {
            CastScope.run(bob, other, ECHO, () -> {
                assertTrue(CastScope.isMarked(alice, fissure, ECHO));
                assertTrue(CastScope.isMarked(bob, other, ECHO));
            });
            assertTrue(CastScope.isMarked(alice, fissure, ECHO));
            assertFalse(CastScope.isMarked(bob, other, ECHO));
        });
    }

    @Test
    @DisplayName("an unmarked cast carries nothing: its work runs as it is")
    void unmarkedIsFree() {
        final Runnable task = () -> {
        };
        assertSame(CastScope.Captured.NONE, CastScope.capture());
        assertSame(task, CastScope.carry(task));
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        return player;
    }
}
