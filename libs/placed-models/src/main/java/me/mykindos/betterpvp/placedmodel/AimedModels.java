package me.mykindos.betterpvp.placedmodel;

import dev.brauw.golem.api.Forma;
import dev.brauw.golem.api.ShownModel;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

/**
 * Shows each builder the model they are about to place, with an outline, or the one they look at. Nobody else sees it. Runs
 * every tick.
 */
@RequiredArgsConstructor
public class AimedModels implements Runnable {

    /** A model without any cubes has no size. */
    private static final double SMALLEST = 0.01;

    private final Forma forma;
    private final ModelDrawer drawer;
    private final Map<UUID, Aimed> shown = new HashMap<>();

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            final Marker marker = PlacedModel.aimedBy(player).orElse(null);
            final Aimed before = shown.get(player.getUniqueId());
            if (marker != (before == null ? null : before.marker)) {
                show(player, marker, before);
            }
        }
        // Golem already took away what someone who left was shown
        shown.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    private void show(Player player, Marker marker, Aimed before) {
        final PlacedModel placed = marker == null ? null : PlacedModel.of(marker).orElseThrow();
        ShownModel model = before == null ? null : before.model;
        final Double room = marker == null ? null : PlacedModel.roomOf(marker).orElse(null);
        // Only its place and size change while someone aims, and those move smoothly
        if (model != null && (placed == null || !placed.toBuilder().size(1).build().equals(before.placed) || room == null != (before.box == null))) {
            model.remove();
            model = null;
        }
        if (placed == null) {
            shown.remove(player.getUniqueId());
            return;
        }
        BoundingBox box = model == null ? null : before.box;
        if (model == null) {
            model = forma.spawn(placed.getModel(), marker.getLocation(), player).orElse(null);
            if (model != null) {
                box = room == null ? null : model.getBox().shift(marker.getLocation().multiply(-1));
                drawer.dress(marker, model, placed);
                if (room == null) {
                    model.setGlow(Color.WHITE);
                } else {
                    model.setLight(new Display.Brightness(15, 15));
                }
            }
        }
        if (model != null && room != null) {
            // It turns around its own origin, so its farthest corner needs room on every side
            final double wide = 2 * Math.hypot(Math.max(-box.getMinX(), box.getMaxX()), Math.max(-box.getMinZ(), box.getMaxZ()));
            final double size = room / Math.max(SMALLEST, Math.max(wide, box.getHeight()));
            model.setLocation(marker.getLocation().subtract(0, size * box.getCenterY(), 0));
            model.setSize((float) size);
        } else if (model != null) {
            model.setLocation(marker.getLocation());
            model.setSize(placed.getSize());
        }
        shown.put(player.getUniqueId(), new Aimed(marker, placed.toBuilder().size(1).build(), model, box));
    }

    @Value
    private static class Aimed {

        Marker marker;
        /** What it looks like, whatever its size. */
        PlacedModel placed;
        /** Null when this server doesn't have it. */
        ShownModel model;
        /** Around it when it is as large as it was made, from its own origin. Null for one that is about to be placed. */
        BoundingBox box;
    }
}
