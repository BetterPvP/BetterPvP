package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Value;
import me.mykindos.betterpvp.buildmod.protocol.ModelMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/** A model that a menu can draw at any moment of its animation. */
final class ModelFigure {

    /** How many moments of an animation it has to fit in its box at. */
    private static final int LOOKS = 12;

    private final ModelMotion motion;
    /** By bone, then number, then moment. */
    private final float[] numbers;
    private final Map<String, Float> sizes;
    private final List<Part> parts = new ArrayList<>();
    /** The corners of all parts, at several moments. */
    private final List<Vector3f> corners = new ArrayList<>();
    /** The turn that the space around it was last worked out for, and that space. */
    private @Nullable Quaternionfc seenFrom;
    private Vector3f[] seen;

    /**
     * @param sizes  how large each bone is in the resource pack, by its name. Only those can be drawn
     * @param colors a list of {@code <colour>} and {@code <bone>=<colour>}, or nothing
     */
    ModelFigure(ModelMotion motion, float[] numbers, Map<String, Float> sizes, @Nullable String colors) {
        this.motion = motion;
        this.numbers = numbers;
        this.sizes = sizes;
        for (int bone = 0; bone < motion.getBones().size(); bone++) {
            final String name = motion.getBones().get(bone);
            if (sizes.containsKey(name)) {
                parts.add(new Part(bone, itemOf(name, colorOf(name, colors))));
            }
        }
        final int looks = Math.min(LOOKS, motion.getMoments());
        for (int look = 0; look < looks; look++) {
            final float seconds = motion.getSeconds() * look / looks;
            parts.forEach(part -> addCorners(part, placeOf(part, seconds)));
        }
    }

    ModelFigure colored(@Nullable String colors) {
        return new ModelFigure(motion, numbers, sizes, colors);
    }

    /** The bone is named by the end of its name in the pack, which can have tags in front. */
    private static @Nullable Integer colorOf(String bone, @Nullable String colors) {
        Integer color = null;
        for (String entry : colors == null ? new String[0] : colors.split(",")) {
            final String[] words = entry.strip().split("\\s*=\\s*", 2);
            final String wanted = words[words.length - 1];
            final Integer read = TextColor.parseColor(wanted.matches("[0-9A-Fa-f]{6}") ? "#" + wanted : wanted.toLowerCase(Locale.ROOT)).result().map(TextColor::getValue).orElse(null);
            if (words.length == 1) {
                color = color == null ? read : color;
            } else if (bone.equalsIgnoreCase(words[0]) || bone.endsWith("_" + words[0].toLowerCase(Locale.ROOT))) {
                return read;
            }
        }
        return color;
    }

    private ItemStackRenderState itemOf(String bone, @Nullable Integer color) {
        final ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("golem", motion.getModel() + "/" + bone));
        if (color != null) {
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        }
        final ItemStackRenderState item = new ItemStackRenderState();
        final Minecraft client = Minecraft.getInstance();
        client.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.NONE, client.level, null, 0);
        return item;
    }

    private void addCorners(Part part, Matrix4f place) {
        final AABB box = part.item.getModelBoundingBox();
        for (int corner = 0; corner < 8; corner++) {
            corners.add(place.transformPosition(new Vector3f((float) ((corner & 1) == 0 ? box.minX : box.maxX),
                    (float) ((corner & 2) == 0 ? box.minY : box.maxY), (float) ((corner & 4) == 0 ? box.minZ : box.maxZ))));
        }
    }

    boolean isEmpty() {
        return parts.isEmpty();
    }

    /** Where every part is, some time after the animation started. */
    List<Placed> at(double seconds) {
        return parts.stream().map(part -> new Placed(part.item, placeOf(part, seconds))).toList();
    }

    private Matrix4f placeOf(Part part, double seconds) {
        final int moments = motion.getMoments();
        final double moment = motion.getSeconds() == 0 ? 0 : seconds / motion.getSeconds() % 1 * moments;
        final int before = Math.min((int) moment, moments - 1);
        final int after = (before + 1) % moments;
        final float between = (float) (moment - before);
        final float[] mixed = new float[ModelMotion.NUMBERS];
        final Quaternionf first = turn(part.bone, before);
        final Quaternionf turn = first.nlerp(turn(part.bone, after), between);
        for (int number = 0; number < mixed.length; number++) {
            final float from = number(part.bone, number, before);
            mixed[number] = from + (number(part.bone, number, after) - from) * between;
        }
        // Golem's pack has bones smaller than they are when the game doesn't allow them that large
        final float size = 1 / sizes.get(motion.getBones().get(part.bone));
        // The game turns items by half a turn, and Golem counts on that
        return new Matrix4f().translation(mixed[0], mixed[1], mixed[2]).rotate(turn).scale(mixed[7] * size, mixed[8] * size, mixed[9] * size).rotateY((float) Math.PI);
    }

    private Quaternionf turn(int bone, int moment) {
        return new Quaternionf(number(bone, 3, moment), number(bone, 4, moment), number(bone, 5, moment), number(bone, 6, moment));
    }

    private float number(int bone, int number, int moment) {
        return numbers[(bone * ModelMotion.NUMBERS + number) * motion.getMoments() + moment];
    }

    /** The lowest and the highest corner of the space it takes, seen from the way it is turned. */
    Vector3f[] around(Quaternionfc turn) {
        if (!turn.equals(seenFrom)) {
            seenFrom = turn;
            seen = new Vector3f[]{new Vector3f(Float.POSITIVE_INFINITY), new Vector3f(Float.NEGATIVE_INFINITY)};
            for (Vector3f corner : corners) {
                final Vector3f turned = turn.transform(corner, new Vector3f());
                seen[0].min(turned);
                seen[1].max(turned);
            }
        }
        return seen;
    }

    @Value
    private static class Part {

        int bone;
        ItemStackRenderState item;
    }

    /** A part and where it is, in blocks. */
    @Value
    static class Placed {

        ItemStackRenderState item;
        Matrix4f place;
    }
}
