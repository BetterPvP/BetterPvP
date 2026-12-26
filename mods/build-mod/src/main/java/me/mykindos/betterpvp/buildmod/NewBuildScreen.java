package me.mykindos.betterpvp.buildmod;

import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Names a new build and picks what it starts as. */
final class NewBuildScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    /** From the top of a label to what it is about. */
    private static final int LABEL = 12;
    private static final int LONGEST_NAME = 32;

    private final BuildAlbum album;
    private final @Nullable Screen parent;
    /** The build or uploaded world the player is in. */
    private final @Nullable String here;
    /** What to start as a copy of. */
    private @Nullable String from;
    private final String suggestion;
    private EditBox name;

    NewBuildScreen(BuildAlbum album, @Nullable Screen parent, @Nullable String here, @Nullable String from, String suggestion) {
        super(Component.translatable("betterpvp-build.new.title"), 260, 158);
        this.album = album;
        this.parent = parent;
        this.here = here;
        this.from = from;
        this.suggestion = suggestion;
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int half = (inside - GAP) / 2;
        final int last = top + panelHeight - PADDING - ROW;
        final Button create = Button.builder(Component.translatable("betterpvp-build.new.create"), button -> create())
                .bounds(x, last, half, ROW).build();

        final EditBox before = name;
        name = new EditBox(font, x, nameLabel() + LABEL, inside, ROW, Component.translatable("betterpvp-build.new.name"));
        name.setMaxLength(LONGEST_NAME);
        // Kept when the window changes size, with what was typed
        name.setValue(before == null ? suggestion : before.getValue());
        name.setResponder(text -> create.active = !text.isBlank());
        create.active = !name.getValue().isBlank();
        addRenderableWidget(name);

        final int third = (inside - 2 * GAP) / 3;
        final int choices = startLabel() + LABEL;
        final boolean fromHere = from != null && from.equals(here);
        final boolean fromOther = from != null && !fromHere;
        addRenderableWidget(new ChoiceButton(x, choices, third, ROW, Component.translatable("betterpvp-build.new.empty"),
                from == null, () -> start(null)));
        addRenderableWidget(new ChoiceButton(x + third + GAP, choices, third, ROW, Component.translatable("betterpvp-build.new.world"),
                fromHere, () -> start(here))).active = here != null;
        addRenderableWidget(new ChoiceButton(x + inside - third, choices, third, ROW,
                fromOther ? Component.literal(from) : Component.translatable("betterpvp-build.new.copy"),
                fromOther, () -> minecraft.gui.setScreen(BuildsScreen.toPick(album, this, picked -> from = picked))));

        addRenderableWidget(create);
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.cancel"), button -> onClose())
                .bounds(x + inside - half, last, half, ROW).build());
    }

    private void start(@Nullable String from) {
        this.from = from;
        rebuildWidgets();
    }

    private int nameLabel() {
        return top + HEADER + 10;
    }

    private int startLabel() {
        return nameLabel() + LABEL + ROW + 9;
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(name);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        graphics.text(font, Component.translatable("betterpvp-build.new.name"), left + PADDING, nameLabel(), GRAY);
        graphics.text(font, Component.translatable("betterpvp-build.new.start"), left + PADDING, startLabel(), GRAY);
    }

    /** Back to the game, where the server says how it goes. */
    private void create() {
        minecraft.gui.setScreen(null);
        ClientPlayNetworking.send(BuildPayload.of(new CreateBuild(name.getValue().strip(), from)));
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
