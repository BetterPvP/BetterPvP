package me.mykindos.betterpvp.game.framework.model.setting.hotbar;

import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.core.components.champions.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A hotbar layout spends a fixed budget of tokens across up to 36 inventory slots, and every build starts from a kit
 * that spends exactly the default budget.
 */
@DisplayName("A hotbar layout")
class HotBarLayoutTest {

    @Test
    @DisplayName("spends tokens on what it holds, and can't take what it can't afford")
    void spendsTokens() {
        final HotBarLayout layout = new HotBarLayout(build(Role.KNIGHT, 1), 6);
        layout.setSlot(0, HotBarItem.POWER_SWORD);

        assertEquals(2, layout.getRemainingTokens());
        assertTrue(layout.canAddItem(HotBarItem.STANDARD_AXE));
        assertFalse(layout.canAddItem(HotBarItem.POWER_AXE));

        layout.removeSlot(0);
        assertEquals(6, layout.getRemainingTokens());
    }

    @Test
    @DisplayName("a replaced slot refunds what it held")
    void replacingRefunds() {
        final HotBarLayout layout = new HotBarLayout(build(Role.KNIGHT, 1), 10);
        layout.setSlot(0, HotBarItem.POWER_SWORD);

        layout.setSlot(0, HotBarItem.MUSHROOM_STEW);

        assertEquals(9, layout.getRemainingTokens());
    }

    @Test
    @DisplayName("only has the 36 inventory slots")
    void onlyInventorySlots() {
        final HotBarLayout layout = new HotBarLayout(build(Role.KNIGHT, 1), 10);

        layout.setSlot(35, HotBarItem.MUSHROOM_STEW);

        assertThrows(IllegalArgumentException.class, () -> layout.setSlot(36, HotBarItem.MUSHROOM_STEW));
        assertThrows(IllegalArgumentException.class, () -> layout.setSlot(-1, HotBarItem.MUSHROOM_STEW));
        assertThrows(IllegalArgumentException.class,
                () -> new HotBarLayout(build(Role.KNIGHT, 1), Map.of(36, HotBarItem.BOW), 10));
    }

    @Test
    @DisplayName("copies another layout only on the same budget")
    void copiesOnTheSameBudget() {
        final HotBarLayout layout = new HotBarLayout(build(Role.KNIGHT, 1), 10);
        final HotBarLayout other = new HotBarLayout(build(Role.KNIGHT, 1), 10);
        other.setSlot(4, HotBarItem.ENERGY_APPLE);

        layout.copy(other);

        assertEquals(Map.of(4, HotBarItem.ENERGY_APPLE), layout.getLayout());
        assertThrows(IllegalArgumentException.class, () -> layout.copy(new HotBarLayout(build(Role.KNIGHT, 1), 12)));
    }

    @Test
    @DisplayName("archers start with a sword, an axe, a bow, arrows and four stews")
    void archersStartWithABow() {
        for (Role role : List.of(Role.ASSASSIN, Role.RANGER)) {
            final HotBarLayout layout = HotBarLayoutManager.getDefaultHotbarLayout(build(role, 1), 10);

            assertEquals(List.of(HotBarItem.STANDARD_SWORD, HotBarItem.STANDARD_AXE, HotBarItem.BOW, HotBarItem.ARROWS,
                    HotBarItem.MUSHROOM_STEW, HotBarItem.MUSHROOM_STEW, HotBarItem.MUSHROOM_STEW,
                    HotBarItem.MUSHROOM_STEW), slots(layout));
        }
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ASSASSIN", "RANGER"}, mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("everyone else starts with a sword, an axe and six stews")
    void othersStartWithStews(Role role) {
        final HotBarLayout layout = HotBarLayoutManager.getDefaultHotbarLayout(build(role, 1), 10);

        assertEquals(List.of(HotBarItem.STANDARD_SWORD, HotBarItem.STANDARD_AXE, HotBarItem.MUSHROOM_STEW,
                HotBarItem.MUSHROOM_STEW, HotBarItem.MUSHROOM_STEW, HotBarItem.MUSHROOM_STEW,
                HotBarItem.MUSHROOM_STEW, HotBarItem.MUSHROOM_STEW), slots(layout));
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    @DisplayName("the starting kit spends exactly the default budget of ten tokens")
    void theStartingKitFitsTheBudget(Role role) {
        assertEquals(0, HotBarLayoutManager.getDefaultHotbarLayout(build(role, 1), 10).getRemainingTokens());
    }

    private static List<HotBarItem> slots(HotBarLayout layout) {
        return IntStream.range(0, 36)
                .mapToObj(slot -> layout.getSlot(slot).orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }

    static RoleBuild build(Role role, int id) {
        final RoleBuild build = mock(RoleBuild.class);
        when(build.getRole()).thenReturn(role);
        when(build.getId()).thenReturn(id);
        return build;
    }

}
