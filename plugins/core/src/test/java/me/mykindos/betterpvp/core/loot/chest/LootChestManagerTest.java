package me.mykindos.betterpvp.core.loot.chest;

import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.models.Models;
import org.bukkit.Location;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Loot chests that wait to be opened")
class LootChestManagerTest {

    private final Models models = mock(Models.class);
    private final ShownModel chest = mock(ShownModel.class);
    private final Runnable loot = mock(Runnable.class);
    private final LootChestManager chests = new LootChestManager(models);

    @Test
    @DisplayName("a chest can be clicked, and gives its loot once")
    void opensOnce() {
        final Location at = mock(Location.class);
        when(models.place("captain_chest", at)).thenReturn(chest);

        chests.whenOpened(chests.place("captain_chest", at), loot);
        chests.open(chest);
        chests.open(chest);

        verify(chest).setClickable(true);
        verify(loot, times(1)).run();
    }

    @Test
    @DisplayName("another model gives nothing, and neither does a chest whose world is gone")
    void nothing() {
        chests.whenOpened(chest, loot);
        chests.open(mock(ShownModel.class));
        when(chest.isRemoved()).thenReturn(true);
        chests.forgetRemoved();
        chests.open(chest);

        verify(loot, never()).run();
    }
}
