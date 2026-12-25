package me.mykindos.betterpvp.buildmod;

import java.util.List;
import me.mykindos.betterpvp.buildmod.protocol.PublishBuild;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Publishes the build the player is in, as one of the places of the game or without one. */
final class PublishScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    /** From the top of a label to what it is about. */
    private static final int LABEL = 12;
    private static final int CHANGE = 72;
    private static final int BOX_FILL = 0xFF0B0909;

    private final PublishOptions options;
    /** Null to publish it without one. */
    private @Nullable PublishOptions.Place place;

    /** Starts on the place it is live as, if any. */
    PublishScreen(PublishOptions options) {
        super(Component.translatable("betterpvp-build.publish.title", options.getBuild()), 260, 246);
        this.options = options;
        this.place = options.getPlaces().stream().filter(choice -> options.getBuild().equals(choice.getLive())).findFirst().orElse(null);
    }

    /** Any server can send them, and broken ones would crash the game. */
    static boolean isUsable(PublishOptions options) {
        return options.getBuild() != null && options.getMissingModels() != null && options.getMissingModels().stream().allMatch(model -> model != null && model.getName() != null)
                && options.getPlaces() != null && options.getPlaces().stream().allMatch(place ->
                place != null && place.getName() != null && place.getDatapoints() != null
                        && place.getDatapoints().stream().allMatch(point -> point != null && point.getName() != null));
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int last = top + panelHeight - PADDING - ROW;
        final int half = (inside - GAP) / 2;
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.publish.change"),
                button -> minecraft.gui.setScreen(new PlacesScreen(this, options.getPlaces(), picked -> place = picked)))
                .bounds(x + inside - CHANGE, placeLabel() + LABEL, CHANGE, ROW).build());

        final List<PublishOptions.Datapoint> datapoints = place == null ? List.of() : place.getDatapoints();
        final int first = pointsLabel() + LABEL;
        final DatapointList list = new DatapointList(minecraft, x, first, inside, last - GAP - first);
        list.show(options.getMissingModels(), datapoints);
        addRenderableWidget(list);
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.publish.publish"), button -> publish())
                .bounds(x, last, half, ROW).build()).active = options.getMissingModels().isEmpty() && datapoints.stream().allMatch(PublishOptions.Datapoint::isPlaced);
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose())
                .bounds(x + inside - half, last, half, ROW).build());
    }

    private int placeLabel() {
        return top + HEADER + 10;
    }

    private int pointsLabel() {
        return placeLabel() + LABEL + ROW + 9;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        final int x = left + PADDING;
        final int y = placeLabel() + LABEL;
        graphics.text(font, Component.translatable("betterpvp-build.publish.place"), x, placeLabel(), GRAY);
        graphics.fill(x, y, left + panelWidth - PADDING - CHANGE - GAP, y + ROW, IRON_SHADE);
        graphics.fill(x + 1, y + 1, left + panelWidth - PADDING - CHANGE - GAP - 1, y + ROW - 1, BOX_FILL);
        // Capitals are 7 high
        graphics.text(font, place == null ? Component.translatable("betterpvp-build.publish.nothing") : Component.literal(place.getName()),
                x + 7, y + (ROW - 7 + 1) / 2, WHITE);
        if (place != null || !options.getMissingModels().isEmpty()) {
            graphics.text(font, Component.translatable("betterpvp-build.publish.needs"), x, pointsLabel(), GRAY);
        }
    }

    /** Asks first, since players see it. */
    private void publish() {
        final Component title = place == null ? Component.translatable("betterpvp-build.publish.sure", options.getBuild())
                : Component.translatable("betterpvp-build.publish.sure-as", options.getBuild(), place.getName());
        final Component effect = place == null ? Component.translatable("betterpvp-build.publish.unseen")
                : place.getLive() == null || place.getLive().equals(options.getBuild()) ? Component.translatable("betterpvp-build.publish.seen")
                : Component.translatable("betterpvp-build.publish.replaces", place.getLive());
        confirm(this, title, effect, new PublishBuild(options.getBuild(), place == null ? null : place.getName()));
    }

    /** Goes back to the game when it is sent, where the server says how it goes. */
    static void confirm(Screen from, Component title, Component effect, Object message) {
        final Minecraft client = Minecraft.getInstance();
        client.gui.setScreen(new ConfirmScreen(sure -> {
            client.gui.setScreen(sure ? null : from);
            if (sure) {
                ClientPlayNetworking.send(BuildPayload.of(message));
            }
        }, title, effect, Component.translatable("betterpvp-build.publish.publish"), Component.translatable("betterpvp-build.cancel")));
    }
}
