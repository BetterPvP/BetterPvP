package me.mykindos.betterpvp.core.menu.dialog.screen;

import me.mykindos.betterpvp.core.menu.dialog.CanvasElement;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.object.ObjectContents;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * {@code core:portrait}: the upper body of a player skin, drawn in 3D by the pack's text shader. Properties:
 * <ul>
 *   <li>{@code texture}: a template naming the 64x64 skin texture, such as {@code modelengine:entity/models/farmer}</li>
 *   <li>{@code size}: width and height in pixels, an even number from 8 to 64</li>
 *   <li>{@code tooltip}: a template for the text shown while the mouse is on its top left corner, where the client
 *   finds the face the portrait grows from. An element below it covers the rest</li>
 * </ul>
 * It must start on a later 9 px row than the art behind it.
 */
class PortraitElement implements ElementType {

    /** The size of the face glyph the shader grows into the portrait. */
    private static final int FACE = 8;
    private static final int ROW = 9;
    /** The low three bits of every channel, which {@code text.vsh} knows a portrait by. */
    private static final int SIGNATURE = 5;

    @Override
    public List<String> validate(Node.Custom node) {
        final Map<String, Object> properties = node.getProperties();
        if (!(properties.get("texture") instanceof String)) {
            return List.of("needs a texture template");
        }
        if (!(properties.get("size") instanceof Number size) || size.intValue() % 2 != 0 || size.intValue() < FACE
                || size.intValue() > 64) {
            return List.of("needs an even size from 8 to 64");
        }
        return List.of();
    }

    @Override
    public void render(Node.Custom node, RenderContext context) {
        final Map<String, Object> properties = node.getProperties();
        final int size = ((Number) properties.get("size")).intValue();
        // An object has no font to shift it down its row with, so the shader does that too.
        final int down = context.getOriginY() % ROW;
        // The client caches a head's texture by its profile and keeps it after a resource pack reload has freed it, so
        // each render needs a profile of its own. With only a name or only an id, the client would look it up at Mojang.
        final Component face = Component.object(ObjectContents.playerHead()
                        .name("portrait")
                        .id(UUID.randomUUID())
                        .texture(Key.key(Expressions.text(context.evaluate((String) properties.get("texture")))))
                        .hat(false)
                        .build())
                .color(TextColor.color(SIGNATURE, channel(size / 2 - 1), channel(down)))
                .shadowColor(ShadowColor.none());
        final CanvasElement placed = context.getCanvas().place(context.getOriginX(), context.getOriginY() - down, face, FACE, ROW);
        if (properties.get("tooltip") instanceof String tooltip) {
            placed.tooltip(context.text(TextSpec.of(tooltip)));
        }
    }

    private static int channel(int value) {
        return value << 3 | SIGNATURE;
    }
}
