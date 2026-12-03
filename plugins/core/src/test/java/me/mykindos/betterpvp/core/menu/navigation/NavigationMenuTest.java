package me.mykindos.betterpvp.core.menu.navigation;

import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The navigator puts its last destination in the centre and scatters the rest without overlapping them. */
class NavigationMenuTest {

    private static final int CENTRE = 4 * 9 + 4;

    private final List<String> chosen = new ArrayList<>();
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aNavigatorNeedsSomewhereToGo() {
        assertThrows(IllegalArgumentException.class, () -> new NavigationMenu(List.of()));
    }

    @Test
    void leftClickingTheCentreClosesTheMenuAndGoesToTheLastDestination() {
        new NavigationMenu(List.of(place("Harbour", 1), place("Market", 2), place("Spawn", 3))).show(player);
        assertEquals(3, MenuWindows.shown(player).getItem(CENTRE).getAmount());

        MenuWindows.click(player, CENTRE, ClickType.RIGHT);
        assertEquals(List.of(), chosen, "only a left click chooses");

        MenuWindows.click(player, CENTRE, ClickType.LEFT);

        assertEquals(List.of("Spawn"), chosen);
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(player));
    }

    // Placement is random, so it is checked several times
    @RepeatedTest(5)
    void everyDestinationGetsASlotOfItsOwnEvenWhenTheSidesFillUp() {
        final List<Destination> places = IntStream.rangeClosed(1, 30).mapToObj(i -> place("Place " + i, i)).toList();
        final NavigationMenu menu = new NavigationMenu(places);
        menu.show(player);

        final Inventory shown = MenuWindows.shown(player);
        final List<Integer> amounts = Arrays.stream(shown.getContents()).filter(Objects::nonNull)
                .map(ItemStack::getAmount).sorted().toList();
        assertEquals(IntStream.rangeClosed(1, 30).boxed().toList(), amounts);
        assertEquals(30, menu.getDestinations().size());
    }

    private Destination place(String name, int marker) {
        return new Destination() {
            @Override
            public @NotNull Component displayName() {
                return Component.text(name);
            }

            @Override
            public @NotNull ItemView icon() {
                return ItemView.of(new ItemStack(Material.COMPASS, marker));
            }

            @Override
            public void select(@NotNull Player traveller) {
                chosen.add(name);
            }
        };
    }
}
