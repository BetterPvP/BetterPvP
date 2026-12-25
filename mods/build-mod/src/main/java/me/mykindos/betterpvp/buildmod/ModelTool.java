package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.AimModel;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The slot of the bar that places models. The server shows the model where it would stand while someone aims, so they see
 * the real one. A click places it there without a form, and the next click places another.
 */
@RequiredArgsConstructor
final class ModelTool {

    private static final double REACH = 96;
    private static final int TURN = 15;
    private static final int FACING = 45;
    private static final int REST = 10;
    private static final float SMALLEST = 0.1F;
    private static final float LARGEST = 16;

    private final DatapointTools tools;
    /** The model to place. Null when a click would remove one instead. */
    private @Nullable DatapointDraft hand;
    private float yaw;
    /** What the server was last told to show. */
    private @Nullable Datapoint aimed;
    /** How many ticks a click does nothing, so that a double click doesn't remove what just moved. */
    private int rest;
    /** Whether they know how to turn it. */
    private boolean turned;

    boolean isHolding() {
        return hand != null;
    }

    /** Takes a model to place, or one that is placed and moves. */
    void take(DatapointDraft draft, float yaw) {
        this.hand = draft;
        this.yaw = wrap(yaw);
    }

    void drop() {
        hand = null;
    }

    Component label() {
        if (hand == null) {
            return Component.translatable("betterpvp-build.shape.model");
        }
        final String size = String.format(Locale.ROOT, "%.1f", sizeOf(hand.getProperties()));
        final Component holding = Component.literal(hand.getProperties().get("model") + "  " + Math.round(yaw) + "°  x" + size);
        return turned ? holding : Component.translatable("betterpvp-build.bar.model");
    }

    /** The list of every model, with those that stand nearby first. */
    void pick(Minecraft client) {
        final DatapointType type = tools.getView().typeOf(Datapoint.MODEL);
        if (type == null) {
            return;
        }
        tools.forgetChoices();
        client.gui.setScreen(new PickScreen(null, Component.translatable("betterpvp-build.pick.model"), Component.translatable("betterpvp-build.builds.search"), search -> {
            final List<PickList.Line> lines = new ArrayList<>();
            final List<String> near = tools.getView().valuesOf(Datapoint.MODEL, "model").stream().filter(name -> DatapointPicks.matches(name, search)).toList();
            final List<String> all = tools.choices(type, type.property("model"), search).getValues();
            Stream.of("pick.used", "pick.models").forEach(heading -> {
                final List<String> names = heading.equals("pick.used") ? near : all.stream().filter(name -> !near.contains(name)).toList();
                if (!names.isEmpty()) {
                    lines.add(PickList.Line.heading(heading));
                    names.forEach(name -> lines.add(new PickList.Line(name, "", () -> choose(client, type, name))));
                }
            });
            if (lines.isEmpty() && !search.isEmpty()) {
                // The server takes any name while it can't read the asset store
                lines.add(new PickList.Line(search, "", () -> choose(client, type, search)));
            }
            return lines;
        }, null, null));
    }

    private void choose(Minecraft client, DatapointType type, String name) {
        final DatapointDraft draft = new DatapointDraft(Shape.PERSPECTIVE);
        draft.become(type);
        draft.getProperties().put("model", name);
        // It starts out facing them
        take(draft, Math.round((client.player.getYRot() + 180) / FACING) * FACING);
        client.gui.setScreen(null);
    }

    private static float wrap(float degrees) {
        return ((degrees % 360) + 360) % 360;
    }

    static float sizeOf(Map<String, String> properties) {
        try {
            return Math.clamp(Float.parseFloat(properties.getOrDefault("size", "1")), SMALLEST, LARGEST);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    void scroll(Minecraft client, int steps) {
        turned = true;
        // Flying down is on shift as well, so control does the same
        if (client.hasShiftDown() || client.hasControlDown()) {
            final int tenths = Math.round(sizeOf(hand.getProperties()) * 10);
            // Large ones take larger steps
            final int changed = tenths + steps * (tenths < 20 || tenths == 20 && steps < 0 ? 1 : 5);
            hand.getProperties().put("size", String.format(Locale.ROOT, "%.1f", Math.clamp(changed / 10F, SMALLEST, LARGEST)));
        } else {
            yaw = wrap(yaw + steps * TURN);
        }
    }

    /** On a quarter of a block, and on the surface that is aimed at. Empty in the air. */
    private static Optional<Datapoint.Position> spot(Minecraft client) {
        if (!(client.player.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) {
            return Optional.empty();
        }
        final Vec3 at = hit.getLocation();
        final boolean floor = hit.getDirection() == Direction.UP;
        return Optional.of(new Datapoint.Position(quarter(at.x), floor ? at.y : quarter(at.y), quarter(at.z)));
    }

    private static double quarter(double coordinate) {
        return Math.round(coordinate * 4) / 4.0;
    }

    void click(Minecraft client) {
        if (rest > 0) {
            return;
        }
        if (hand == null) {
            tools.getView().aimedAt(client).ifPresentOrElse(model -> tools.delete(new DatapointDraft(model, null)), () -> pick(client));
            return;
        }
        final Optional<Datapoint.Position> spot = spot(client);
        if (spot.isEmpty()) {
            return;
        }
        final DatapointDraft placed = hand;
        placed.place(List.of(spot.get()), yaw, 0);
        if (placed.getId() == null) {
            hand = placed.copy();
        } else {
            hand = null;
            rest = REST;
        }
        new DatapointScreen(tools, placed).save();
    }

    /** Lets the server show what is aimed. */
    void tick(Minecraft client, boolean isChosen) {
        rest = Math.max(0, rest - 1);
        final Datapoint model = !isChosen || hand == null ? null : spot(client).map(at -> {
            hand.place(List.of(at), yaw, 0);
            return hand.toMessage();
        }).orElse(null);
        if (!Objects.equals(model, aimed)) {
            aimed = model;
            ClientPlayNetworking.send(BuildPayload.of(new AimModel(model)));
        }
    }

    void clear() {
        hand = null;
        aimed = null;
    }
}
