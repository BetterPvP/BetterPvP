package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.core.menu.dialog.screen.ActionSpec;
import me.mykindos.betterpvp.core.menu.dialog.screen.ElementType;
import me.mykindos.betterpvp.core.menu.dialog.screen.Node;
import me.mykindos.betterpvp.core.menu.dialog.screen.RenderContext;
import me.mykindos.betterpvp.core.menu.dialog.screen.TextSpec;
import net.kyori.adventure.text.Component;

import java.util.List;
import java.util.Map;

/**
 * {@code clans:map_head}: the face of the captain in the {@code crew} binding, 8 px wide and high. A click calls
 * {@code crew}. It has no font to shift it down its row with, so its y is a multiple of 9.
 */
class MapHeadElement implements ElementType {

    private static final int FACE = 8;
    private static final int LINE = 9;

    @Override
    public List<String> validate(Node.Custom node) {
        return List.of();
    }

    @Override
    public void render(Node.Custom node, RenderContext context) {
        context.getCanvas().place(context.getOriginX(), context.getOriginY(), (Component) context.evaluate("{crew.head}"), FACE, LINE)
                .tooltip(context.text(TextSpec.of("{crew.tip}")))
                .onClick(context.click(new ActionSpec.Call("crew", Map.of("place", "{crew.place}", "captain", "{crew.captain}"))));
    }
}
