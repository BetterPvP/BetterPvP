package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class GreatHallMenuTest {

    @Test
    void theHubOffersEveryPageThereIs() {
        try (PluginHarness harness = ClansHarness.boot()) {
            final GreatHallMenu menu = new GreatHallMenu(mock(HallMenus.class), harness.join("Leader"), Camps.keyFor(7));

            final List<String> pages = IntStream.range(0, 31)
                    .mapToObj(slot -> view(menu, slot))
                    .flatMap(entry -> entry.stream())
                    .flatMap(entry -> Stream.of("settlers", "hiring", "wages", "crews", "farm", "construction",
                                    "upgrades", "permissions")
                            .filter(page -> mentions(entry.getDisplayName(), "clans.camp.hall." + page + ".name")))
                    .toList();

            assertEquals(List.of("settlers", "hiring", "crews", "farm", "construction", "upgrades", "permissions"), pages);
        }
    }
}
