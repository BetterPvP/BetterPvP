package me.mykindos.betterpvp.core.models;

import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.format.Bone;
import dev.brauw.golem.format.Cube;
import dev.brauw.golem.format.Hitbox;
import dev.brauw.golem.format.Model;
import org.bukkit.Color;
import org.joml.Vector3f;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("ModelTint")
class ModelTintTest {

    @Test
    @DisplayName("a bare hex colour tints the whole model")
    void bareHex() {
        final ModelTint tint = ModelTint.parse("ff8800").orElseThrow();
        assertEquals(Color.fromRGB(0xFF8800), tint.getOverall());
        assertTrue(tint.getByBone().isEmpty());
    }

    @Test
    @DisplayName("a leading # is optional")
    void hashIsOptional() {
        assertEquals(ModelTint.parse("ff8800"), ModelTint.parse("#ff8800"));
    }

    @Test
    @DisplayName("vanilla colour names resolve")
    void colourName() {
        assertEquals(Color.fromRGB(0x000000), ModelTint.parse("black").orElseThrow().getOverall());
        assertEquals(Color.fromRGB(0xFF5555), ModelTint.parse("red").orElseThrow().getOverall());
        assertEquals(Color.fromRGB(0xFF55FF), ModelTint.parse("light_purple").orElseThrow().getOverall());
    }

    @Test
    @DisplayName("black is a tint like any other, not an absent one")
    void blackIsATint() {
        final ModelTint tint = ModelTint.parse("000000").orElseThrow();
        assertEquals(Color.fromRGB(0x000000), tint.getOverall());
    }

    @Test
    @DisplayName("bone=colour entries tint only that bone")
    void perBone() {
        final ModelTint tint = ModelTint.parse("flame=ffdd66,frame=black").orElseThrow();
        assertNull(tint.getOverall());
        assertEquals(Color.fromRGB(0xFFDD66), tint.getByBone().get("flame"));
        assertEquals(Color.fromRGB(0x000000), tint.getByBone().get("frame"));
    }

    @Test
    @DisplayName("a bare colour and per-bone overrides combine")
    void overallPlusPerBone() {
        final ModelTint tint = ModelTint.parse("66aa88, flame = ffdd66").orElseThrow();
        assertEquals(Color.fromRGB(0x66AA88), tint.getOverall());
        assertEquals(Color.fromRGB(0xFFDD66), tint.getByBone().get("flame"));
    }

    @Test
    @DisplayName("bone names are matched case-insensitively")
    void boneNamesLowerCased() {
        assertEquals(Color.fromRGB(0x000000), ModelTint.parse("Flame=black").orElseThrow().getByBone().get("flame"));
    }

    @Test
    @DisplayName("blank and malformed specs parse to nothing rather than to a default colour")
    void rejectsGarbage() {
        assertEquals(Optional.empty(), ModelTint.parse(""));
        assertEquals(Optional.empty(), ModelTint.parse("   "));
        assertEquals(Optional.empty(), ModelTint.parse("puce"));
        assertEquals(Optional.empty(), ModelTint.parse("ff88"));
        assertEquals(Optional.empty(), ModelTint.parse("gggggg"));
        assertEquals(Optional.empty(), ModelTint.parse("flame="));
        assertEquals(Optional.empty(), ModelTint.parse("ff8800,flame=nonsense"));
    }

    @Test
    @DisplayName("colours the model, then the bones it names that have cubes, and reports the others")
    void applies() {
        final ShownModel model = mock(ShownModel.class);
        final Bone flame = bone("Flame", List.of(mock(Cube.class)));
        final Bone holder = bone("holder", List.of());
        when(model.getModel()).thenReturn(new Model("lantern", List.of(flame, holder), List.of(), Map.of(), Hitbox.DEFAULT, 0));

        final Set<String> unknown = ModelTint.parse("66aa88,flame=ffdd66,holder=red,wick=black").orElseThrow().apply(model);

        final InOrder order = inOrder(model);
        order.verify(model).setColour(Color.fromRGB(0x66AA88));
        order.verify(model).setColour("Flame", Color.fromRGB(0xFFDD66));
        assertEquals(Set.of("holder", "wick"), unknown);
        verify(model, times(1)).setColour(anyString(), any());
    }

    private static Bone bone(String id, List<Cube> cubes) {
        return new Bone(id, id, List.of(), new Vector3f(), new Vector3f(), cubes, false, List.of());
    }
}
