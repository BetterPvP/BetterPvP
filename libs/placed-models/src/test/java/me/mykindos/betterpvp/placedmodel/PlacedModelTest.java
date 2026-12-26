package me.mykindos.betterpvp.placedmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

@DisplayName("Models that stand in a world")
class PlacedModelTest {

    private Location at;

    @BeforeEach
    void boot() {
        at = new Location(MockBukkit.mock().addSimpleWorld("world"), 1.5, 5, -2.25, 135, 0);
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("are read back from their marker as they were placed")
    void readBack() {
        final PlacedModel plain = PlacedModel.builder().model("lamp").build();
        final PlacedModel full = new PlacedModel("sign", "sign_red", 2.5F, 0.5F, "red,post=ffffff", "swing");
        final Marker marker = full.place(at);
        assertEquals(Optional.of(full), PlacedModel.of(marker));
        assertEquals(at, marker.getLocation());
        assertEquals(Optional.of(plain), PlacedModel.of(plain.place(at)));
        assertEquals(1, plain.getSize());
        assertEquals(1, plain.getSpeed());
        assertEquals(Optional.of(full), PlacedModel.ofTags(full.toTags()));
        assertEquals(Optional.of(plain), PlacedModel.ofTags(plain.toTags()));
        assertEquals(Optional.empty(), PlacedModel.ofTags(Set.of("size:1")));
        assertEquals(Optional.empty(), PlacedModel.ofTags(Set.of("model:sign")));
        assertEquals(Optional.empty(), PlacedModel.ofTags(Set.of("model:sign", "size:big")));
        assertEquals(Optional.empty(), PlacedModel.ofTags(Set.of("model:sign", "size:1", "speed:fast")));
    }

    @Test
    @DisplayName("are never another marker or entity")
    void others() {
        assertEquals(Optional.empty(), PlacedModel.of(at.getWorld().spawn(at, Marker.class)));
        assertEquals(Optional.empty(), PlacedModel.of(at.getWorld().spawn(at, ArmorStand.class)));
    }

    @Test
    @DisplayName("are never in the world while someone aims or looks at them")
    void aimed() {
        final Plugin plugin = MockBukkit.createMockPlugin();
        final Player player = MockBukkit.getMock().addPlayer();
        final PlacedModel lamp = PlacedModel.builder().model("lamp").build();
        lamp.aim(plugin, player, at);
        final Marker aimed = PlacedModel.aimedBy(player).orElseThrow();
        assertEquals(Optional.of(lamp), PlacedModel.of(aimed));
        assertEquals(Optional.empty(), PlacedModel.roomOf(aimed));
        lamp.preview(plugin, player, at, 2.5);
        final Marker looked = PlacedModel.aimedBy(player).orElseThrow();
        assertEquals(Optional.of(lamp), PlacedModel.of(looked));
        assertEquals(Optional.of(2.5), PlacedModel.roomOf(looked));
        assertTrue(at.getWorld().getEntitiesByClass(Marker.class).isEmpty());
        PlacedModel.stopAiming(plugin, player);
        assertTrue(PlacedModel.aimedBy(player).isEmpty());
    }

    @Test
    @DisplayName("have the animations that the plugin which draws them left for the others")
    void animations() {
        assertEquals(List.of(), ModelAnimations.of("lamp"));
        ModelAnimations.set(MockBukkit.createMockPlugin(), Map.of("lamp", List.of("idle", "swing")));
        assertEquals(List.of("idle", "swing"), ModelAnimations.of("lamp"));
        assertEquals(List.of(), ModelAnimations.of("sign"));
    }

    @Test
    @DisplayName("have one colour, a colour for a bone, or both")
    void colors() {
        final ModelColors colors = ModelColors.parse("66aa88, Flame = gold,").orElseThrow();
        assertEquals(Color.fromRGB(0x66AA88), colors.getOverall());
        assertEquals(Map.of("flame", Color.fromRGB(0xFFAA00)), colors.getByBone());
        assertTrue(ModelColors.parse("66aa88,flame=warm").isEmpty());
        assertTrue(ModelColors.parse(" ").isEmpty());
    }
}
