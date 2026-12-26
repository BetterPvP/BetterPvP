package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The datapoints of a build from above. North is up. */
final class DatapointMap extends AbstractWidget {

    private static final Identifier GROUND = Identifier.fromNamespaceAndPath("betterpvp-build", "map");
    private static final int NOTHING = 0xFF100D0C;
    private static final int FADED = 0x70FFFFFF;
    /** How many pixels of the picture are in one of the interface. */
    private static final int SHARPNESS = 2;
    private static final double CLOSEST = 16;
    private static final double FURTHEST = 1 / 32.0;
    private static final double ZOOM = 1.25;
    private static final int MARGIN = 12;
    /** How far the mouse can be from a datapoint. */
    private static final int REACH = 4;
    /** Half as wide as an icon with its background. */
    private static final int ICON = 5;
    /** More of one type than this would hide the ground as icons. */
    private static final int MOST_ICONS = 20;

    private final DatapointView view;
    private final MapGround ground;
    /** Hears the datapoints under a click, and whether it was a right click. */
    private final BiConsumer<List<Datapoint>, Boolean> clicked;
    private final DynamicTexture picture;
    private List<Mark> marks = List.of();
    /** The rest fades. */
    Predicate<Datapoint> lit = datapoint -> true;
    /** What is in the middle, and how many pixels of the interface a block takes. */
    private double middleX;
    private double middleZ;
    private double zoom = 1;
    private boolean moved = true;
    private double pressedX;
    private double pressedY;
    private boolean dragged;

    DatapointMap(int x, int y, int width, int height, DatapointView view, MapGround ground, BiConsumer<List<Datapoint>, Boolean> clicked) {
        super(x, y, width, height, Component.translatable("betterpvp-build.datapoints.title"));
        this.view = view;
        this.ground = ground;
        this.clicked = clicked;
        this.picture = new DynamicTexture("Datapoint map", width * SHARPNESS, height * SHARPNESS, false);
        Minecraft.getInstance().getTextureManager().register(GROUND, picture);
    }

    /** Frees the picture. */
    static void close() {
        Minecraft.getInstance().getTextureManager().release(GROUND);
    }

    void show(List<Datapoint> datapoints) {
        final Map<DatapointType, Long> counts = datapoints.stream().map(view::typeOf).filter(Objects::nonNull).collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        marks = datapoints.stream().map(datapoint -> {
            final DatapointType type = view.typeOf(datapoint);
            return new Mark(datapoint, type == null || counts.get(type) > MOST_ICONS ? ItemStack.EMPTY : TypeGrid.iconOf(type));
        }).toList();
    }

    /** Moves so that all of these fit, and the player too. */
    void fit(List<Datapoint> datapoints) {
        final Vec3 player = Minecraft.getInstance().player.position();
        double west = player.x;
        double east = player.x;
        double north = player.z;
        double south = player.z;
        for (Datapoint datapoint : datapoints) {
            for (Datapoint.Position at : datapoint.getPositions()) {
                west = Math.min(west, at.getX());
                east = Math.max(east, at.getX());
                north = Math.min(north, at.getZ());
                south = Math.max(south, at.getZ());
            }
        }
        middleX = (west + east) / 2;
        middleZ = (north + south) / 2;
        zoom = Math.clamp(Math.min((width - 2 * MARGIN) / Math.max(1, east - west), (height - 2 * MARGIN) / Math.max(1, south - north)), FURTHEST, CLOSEST / 4);
        moved = true;
    }

    /** Looks the way another map did, which this one takes the place of. */
    void copy(DatapointMap other) {
        middleX = other.middleX;
        middleZ = other.middleZ;
        zoom = other.zoom;
    }

    private double screenX(double x) {
        return getX() + width / 2.0 + (x - middleX) * zoom;
    }

    private double screenY(double z) {
        return getY() + height / 2.0 + (z - middleZ) * zoom;
    }

    /** What is under the mouse, the nearest first. An area counts where its edge is, so that what is inside can be reached. */
    List<Datapoint> at(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY) ? marks.stream().filter(mark -> lit.test(mark.datapoint) && mark.distance(mouseX, mouseY) <= REACH)
                .sorted((one, other) -> Double.compare(one.distance(mouseX, mouseY), other.distance(mouseX, mouseY))).map(mark -> mark.datapoint).toList() : List.of();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        final double next = Math.clamp(zoom * Math.pow(ZOOM, vertical), FURTHEST, CLOSEST);
        // What is under the mouse stays there
        middleX += (mouseX - getX() - width / 2.0) * (1 / zoom - 1 / next);
        middleZ += (mouseY - getY() - height / 2.0) * (1 / zoom - 1 / next);
        zoom = next;
        moved = true;
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (!isMouseOver(event.x(), event.y())) {
            return false;
        }
        dragged = false;
        pressedX = event.x();
        pressedY = event.y();
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            choose(event, true);
        }
        return true;
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double overX, double overY) {
        // A hand is never quite still
        if (!dragged && Math.hypot(event.x() - pressedX, event.y() - pressedY) < REACH) {
            return;
        }
        middleX -= overX / zoom;
        middleZ -= overY / zoom;
        dragged = true;
        moved = true;
    }

    /** A click that moved the map chooses nothing. */
    @Override
    public void onRelease(MouseButtonEvent event) {
        if (!dragged) {
            choose(event, false);
        }
    }

    private void choose(MouseButtonEvent event, boolean right) {
        final List<Datapoint> found = at(event.x(), event.y());
        if (!found.isEmpty()) {
            playDownSound(Minecraft.getInstance().getSoundManager());
            clicked.accept(found, right);
        }
    }

    private void drawGround() {
        final NativeImage pixels = picture.getPixels();
        final double step = 1 / (zoom * SHARPNESS);
        final double west = middleX - width / 2.0 / zoom;
        final double north = middleZ - height / 2.0 / zoom;
        for (int y = 0; y < pixels.getHeight(); y++) {
            final int z = (int) Math.floor(north + y * step);
            int chunkX = Integer.MAX_VALUE;
            int[] colors = null;
            for (int x = 0; x < pixels.getWidth(); x++) {
                final int blockX = (int) Math.floor(west + x * step);
                if (blockX >> 4 != chunkX) {
                    chunkX = blockX >> 4;
                    colors = ground.chunk(chunkX, z >> 4);
                }
                final int color = colors == null ? 0 : colors[(z & 15) * 16 + (blockX & 15)];
                pixels.setPixel(x, y, color == 0 ? NOTHING : color);
            }
        }
        picture.upload();
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (moved) {
            drawGround();
            moved = false;
        }
        graphics.fill(getX() - 1, getY() - 1, getRight() + 1, getBottom() + 1, PanelScreen.IRON);
        graphics.blit(GROUND, getX(), getY(), getRight(), getBottom(), 0, 1, 0, 1);
        graphics.enableScissor(getX(), getY(), getRight(), getBottom());
        // Icons over dots over areas
        marks.forEach(mark -> mark.drawLines(graphics));
        marks.stream().filter(mark -> mark.icon.isEmpty() || !lit.test(mark.datapoint)).forEach(mark -> mark.drawDot(graphics));
        marks.stream().filter(mark -> !mark.icon.isEmpty() && lit.test(mark.datapoint)).forEach(mark -> mark.drawIcon(graphics));
        final Vec3 player = Minecraft.getInstance().player.position();
        square(graphics, screenX(player.x), screenY(player.z), 3, PanelScreen.EDGE);
        square(graphics, screenX(player.x), screenY(player.z), 2, PanelScreen.WHITE);
        graphics.disableScissor();
        extractTooltip(graphics, mouseX, mouseY);
    }

    private void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        final List<Datapoint> found = at(mouseX, mouseY);
        if (found.isEmpty()) {
            return;
        }
        final Font font = Minecraft.getInstance().font;
        final List<Component> lines = new ArrayList<>();
        found.stream().limit(MARGIN).map(datapoint -> Component.literal(view.nameOf(datapoint)).withColor(view.colorOf(datapoint))).forEach(lines::add);
        lines.add(Component.translatable("betterpvp-build.datapoints." + (found.size() == 1 ? "hint" : "choose")).withColor(PanelScreen.GRAY));
        graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    private static void square(GuiGraphicsExtractor graphics, double x, double y, int half, int color) {
        final int left = (int) Math.round(x) - half;
        final int top = (int) Math.round(y) - half;
        graphics.fill(left, top, left + 2 * half, top + 2 * half, color);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, createNarrationMessage());
    }

    /** A datapoint on the map. */
    private final class Mark {

        private final Datapoint datapoint;
        /** Empty for a dot. */
        private final ItemStack icon;

        private Mark(Datapoint datapoint, ItemStack icon) {
            this.datapoint = datapoint;
            this.icon = icon;
        }

        private boolean isArea() {
            return datapoint.getShape() == Shape.BOX || datapoint.getShape() == Shape.POLYGON;
        }

        /** Where a box of an area is on the screen. The blocks at both corners are part of it. */
        private int[] box(int index) {
            final Datapoint.Position one = datapoint.getPositions().get(index);
            final Datapoint.Position other = datapoint.getPositions().get(index + 1);
            return new int[]{(int) Math.round(screenX(Math.floor(Math.min(one.getX(), other.getX())))), (int) Math.round(screenY(Math.floor(Math.min(one.getZ(), other.getZ())))),
                    (int) Math.round(screenX(Math.floor(Math.max(one.getX(), other.getX())) + 1)), (int) Math.round(screenY(Math.floor(Math.max(one.getZ(), other.getZ())) + 1))};
        }

        private double iconX() {
            return isArea() ? box(0)[0] + ICON : screenX(datapoint.getPositions().getFirst().getX());
        }

        private double iconY() {
            return isArea() ? box(0)[1] + ICON : screenY(datapoint.getPositions().getFirst().getZ());
        }

        private double distance(double mouseX, double mouseY) {
            // All of the icon counts
            double nearest = icon.isEmpty() ? Double.MAX_VALUE : Math.max(Math.abs(iconX() - mouseX), Math.abs(iconY() - mouseY)) - ICON + REACH;
            if (isArea()) {
                for (int index = 0; index + 1 < datapoint.getPositions().size(); index += 2) {
                    final int[] box = box(index);
                    final double outside = Math.hypot(Math.max(0, Math.max(box[0] - mouseX, mouseX - box[2])), Math.max(0, Math.max(box[1] - mouseY, mouseY - box[3])));
                    final double inside = Math.min(Math.min(mouseX - box[0], box[2] - mouseX), Math.min(mouseY - box[1], box[3] - mouseY));
                    nearest = Math.min(nearest, inside > 0 ? inside : outside);
                }
                return nearest;
            }
            for (Datapoint.Position at : datapoint.getPositions()) {
                nearest = Math.min(nearest, Math.hypot(screenX(at.getX()) - mouseX, screenY(at.getZ()) - mouseY));
            }
            return nearest;
        }

        private int color() {
            return lit.test(datapoint) ? view.colorOf(datapoint) : view.colorOf(datapoint) & FADED;
        }

        private void drawLines(GuiGraphicsExtractor graphics) {
            if (isArea()) {
                for (int index = 0; index + 1 < datapoint.getPositions().size(); index += 2) {
                    final int[] box = box(index);
                    graphics.fill(box[0], box[1], box[2], box[1] + 1, color());
                    graphics.fill(box[0], box[3] - 1, box[2], box[3], color());
                    graphics.fill(box[0], box[1], box[0] + 1, box[3], color());
                    graphics.fill(box[2] - 1, box[1], box[2], box[3], color());
                }
            } else if (datapoint.getShape() == Shape.PATH) {
                for (int index = 0; index + 1 < datapoint.getPositions().size(); index++) {
                    drawLine(graphics, datapoint.getPositions().get(index), datapoint.getPositions().get(index + 1));
                }
            }
        }

        private void drawLine(GuiGraphicsExtractor graphics, Datapoint.Position from, Datapoint.Position to) {
            final double overX = (to.getX() - from.getX()) * zoom;
            final double overY = (to.getZ() - from.getZ()) * zoom;
            final int steps = (int) Math.max(Math.abs(overX), Math.abs(overY));
            for (int step = 0; step <= steps; step += 2) {
                final int x = (int) (screenX(from.getX()) + overX * step / Math.max(1, steps));
                final int y = (int) (screenY(from.getZ()) + overY * step / Math.max(1, steps));
                if (x >= getX() && x < getRight() && y >= getY() && y < getBottom()) {
                    graphics.fill(x, y, x + 1, y + 1, color());
                }
            }
        }

        private void drawDot(GuiGraphicsExtractor graphics) {
            if (isArea()) {
                return;
            }
            final Datapoint.Position at = datapoint.getPositions().getFirst();
            if (lit.test(datapoint)) {
                square(graphics, screenX(at.getX()), screenY(at.getZ()), 2, PanelScreen.EDGE);
            }
            square(graphics, screenX(at.getX()), screenY(at.getZ()), 1, color());
        }

        /** Half as large as in an inventory. For an area it is in the corner. */
        private void drawIcon(GuiGraphicsExtractor graphics) {
            final double x = iconX();
            final double y = iconY();
            square(graphics, x, y, ICON, 0xB0000000);
            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(x) - 4, Math.round(y) - 4);
            graphics.pose().scale(0.5F);
            graphics.fakeItem(icon, 0, 0);
            graphics.pose().popMatrix();
        }
    }
}
