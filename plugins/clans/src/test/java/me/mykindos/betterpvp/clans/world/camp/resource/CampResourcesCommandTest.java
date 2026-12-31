package me.mykindos.betterpvp.clans.world.camp.resource;

import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

import static me.mykindos.betterpvp.clans.testing.Messages.sent;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static me.mykindos.betterpvp.clans.testing.Messages.told;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CampResourcesCommandTest {

    private static final long CLAN = 42;

    private final Camps camps = mock(Camps.class);
    private final CampStore store = mock(CampStore.class);
    private final Player player = mock(Player.class);
    private final World world = mock(World.class);
    private final Camp camp = new Camp();
    private final CampResourcesCommand command = new CampResourcesCommand(camps, store,
            new CampResources(store, mock(ResourceChests.class)));

    @BeforeEach
    void setUp() {
        camp.getResources().putAll(Map.of("wood", 5, "stone", 6));
        when(player.getWorld()).thenReturn(world);
        when(camps.clanOf(world)).thenReturn(OptionalLong.of(CLAN));
        when(store.cached(CLAN)).thenReturn(Optional.of(camp));
    }

    @Test
    void oneResourceIsSetOnTheCampThePlayerStandsInAndSaved() {
        command.execute(player, null, "Wood", "250");

        assertEquals(Map.of("wood", 250, "stone", 6), camp.getResources());
        verify(store).changed(CLAN);
        assertTrue(told(player, "clans.command.camp-resources.set"));
        assertTrue(text(sent(player).getFirst()).contains("250"));
    }

    @Test
    void allSetsEveryResource() {
        command.execute(player, null, "all", "0");

        assertEquals(Map.of("wood", 0, "stone", 0, "iron", 0), camp.getResources());
    }

    @Test
    void whatCannotBeSetIsRefusedAndChangesNothing() {
        command.execute(player, null, "wood");
        assertTrue(told(player, "clans.command.camp-resources.usage"));
        command.execute(player, null, "gold", "5");
        assertTrue(told(player, "clans.command.camp-resources.unknown"));

        List.of("-1", "lots", "1.5", String.valueOf(CampResourcesCommand.MAX + 1))
                .forEach(amount -> command.execute(player, null, "wood", amount));
        assertEquals(4, sent(player).stream()
                .filter(message -> text(message).contains("[clans.command.camp-resources.bad-amount]")).count());

        when(camps.clanOf(world)).thenReturn(OptionalLong.empty());
        command.execute(player, null, "wood", "5");
        assertTrue(told(player, "clans.command.camp-resources.not-in-camp"));

        assertEquals(Map.of("wood", 5, "stone", 6), camp.getResources());
        verify(store, never()).changed(anyLong());
    }

    @Test
    void bothArgumentsComplete() {
        assertEquals(List.of("wood", "stone", "iron", "all"), complete(""));
        assertEquals(List.of("stone"), complete("ST"));
        assertEquals(List.of("100", "1000", "10000"), complete("wood", "1"));
        assertTrue(complete("wood", "1", "").isEmpty());
    }

    private List<String> complete(String... args) {
        return command.processTabComplete(mock(CommandSender.class), args);
    }
}
