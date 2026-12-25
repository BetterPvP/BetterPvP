package me.mykindos.betterpvp.buildmod;

import java.util.List;
import me.mykindos.betterpvp.buildmod.protocol.CreatePlot;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Names a new structure and picks its kind. */
final class NewPlotScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    /** From the top of a label to what it is about. */
    private static final int LABEL = 12;
    private static final int LONGEST_NAME = 32;

    private final Screen parent;
    private final List<String> groups;
    private String group;
    private EditBox name;

    NewPlotScreen(Screen parent, List<String> groups) {
        super(Component.translatable("betterpvp-build.plot.title"), 260, 158);
        this.parent = parent;
        this.groups = groups;
        this.group = groups.isEmpty() ? "" : groups.getFirst();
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

        // Kept when the window changes size, with what was typed
        name = new EditBox(font, x, nameLabel() + LABEL, inside, ROW, name, Component.translatable("betterpvp-build.new.name"));
        name.setMaxLength(LONGEST_NAME);
        name.setResponder(text -> create.active = !text.isBlank());
        create.active = !name.getValue().isBlank();
        addRenderableWidget(name);

        for (int index = 0; index < groups.size(); index++) {
            final String choice = groups.get(index);
            final int start = x + (inside + GAP) * index / groups.size();
            final int end = x + (inside + GAP) * (index + 1) / groups.size() - GAP;
            addRenderableWidget(new ChoiceButton(start, kindLabel() + LABEL, end - start, ROW, Component.literal(choice), choice.equals(group), () -> {
                group = choice;
                rebuildWidgets();
            }));
        }
        addRenderableWidget(create);
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.cancel"), button -> onClose())
                .bounds(x + inside - half, last, half, ROW).build());
    }

    private int nameLabel() {
        return top + HEADER + 10;
    }

    private int kindLabel() {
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
        graphics.text(font, Component.translatable("betterpvp-build.plot.kind"), left + PADDING, kindLabel(), GRAY);
    }

    /** Back to the game, where the server takes the player to the plot. */
    private void create() {
        minecraft.gui.setScreen(null);
        ClientPlayNetworking.send(BuildPayload.of(new CreatePlot(name.getValue().strip(), group)));
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
