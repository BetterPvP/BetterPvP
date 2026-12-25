package me.mykindos.betterpvp.buildmod;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Picks the place a build goes live as, with what is live there now. */
final class PlacesScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;

    private final Screen parent;
    private final List<PublishOptions.Place> places;
    private final Consumer<PublishOptions.@Nullable Place> picked;

    PlacesScreen(Screen parent, List<PublishOptions.Place> places, Consumer<PublishOptions.@Nullable Place> picked) {
        super(Component.translatable("betterpvp-build.publish.place"), 260, 246);
        this.parent = parent;
        this.places = places;
        this.picked = picked;
    }

    @Override
    protected void init() {
        super.init();
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;
        addRenderableWidget(new PlaceList(minecraft, left + PADDING, first, inside, last - first - GAP));
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose())
                .bounds(left + PADDING, last, inside, ROW).build());
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private final class PlaceList extends IronList<PlaceList.PlaceRow> {

        private PlaceList(Minecraft client, int x, int y, int width, int height) {
            super(client, x, y, width, height);
            replaceEntries(Stream.concat(Stream.of(new PlaceRow(null)), places.stream().map(PlaceRow::new)).toList());
        }

        @RequiredArgsConstructor
        private final class PlaceRow extends IronList<PlaceRow>.Row {

            private final PublishOptions.@Nullable Place place;

            @Override
            boolean isUsable() {
                return true;
            }

            @Override
            void use() {
                picked.accept(place);
                onClose();
            }

            @Override
            void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
                graphics.text(minecraft.font, getNarration(), getX() + 7, textY, PanelScreen.WHITE);
                if (place != null && place.getLive() != null) {
                    graphics.text(minecraft.font, place.getLive(), right - 7 - minecraft.font.width(place.getLive()), textY, PanelScreen.GRAY);
                }
            }

            @Override
            public Component getNarration() {
                return place == null ? Component.translatable("betterpvp-build.publish.nothing") : Component.literal(place.getName());
            }
        }
    }
}
