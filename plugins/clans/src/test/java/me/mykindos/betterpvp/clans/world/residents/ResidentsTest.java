package me.mykindos.betterpvp.clans.world.residents;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.clans.world.camp.settler.ShippedSettlers;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffects;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.datapoint.RegionTags;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ResidentsTest {

    private final Residents residents = new Residents(mock(ClansSceneObjectFactory.class), mock(SceneInteractionRegistry.class),
            mock(WorldContentService.class), mock(Clans.class), mock(ScriptEffects.class), ShippedSettlers.config());

    @Test
    void residentsWithoutASkinDifferAndLookTheSameInEveryCopyOfAWorld() {
        final World island = mock(World.class);
        final World copy = mock(World.class);
        final RegionTags none = new RegionTags(Set.of());
        for (int x = 0; x < 20; x++) {
            assertEquals(residents.skin(none, new Location(island, x, 64, 0)), residents.skin(none, new Location(copy, x + 0.5, 64, 0.5)));
        }
        final int skins = IntStream.range(0, 20).mapToObj(x -> residents.skin(none, new Location(island, x, 64, 0)))
                .collect(Collectors.toSet()).size();
        assertTrue(skins >= 10, skins + " skins on 20 residents");
    }

    @Test
    void aResidentKeepsTheSkinItNames() {
        assertEquals("skin_farmer", residents.skin(new RegionTags(Set.of("skin:skin_farmer")), new Location(null, 1, 64, 1)));
    }
}
