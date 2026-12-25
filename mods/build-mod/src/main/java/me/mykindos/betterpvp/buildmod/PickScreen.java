package me.mykindos.betterpvp.buildmod;

import java.util.List;
import java.util.function.Function;
import lombok.Getter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Picks one of many things. What there is comes from outside, for what is typed. */
final class PickScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    /** What can be typed can become a value. */
    private static final int LONGEST = 256;

    @Getter
    private final Screen parent;
    private final Component hint;
    private final Function<String, List<PickList.Line>> lines;
    /** A button beside Back. */
    private final @Nullable Component other;
    private final @Nullable Runnable pickOther;
    /** Shown under the list. */
    @Nullable Component foot;
    private EditBox search;
    private PickList list;

    PickScreen(Screen parent, Component title, Component hint, Function<String, List<PickList.Line>> lines, @Nullable Component other, @Nullable Runnable pickOther) {
        super(title, 338, 312);
        this.parent = parent;
        this.hint = hint;
        this.lines = lines;
        this.other = other;
        this.pickOther = pickOther;
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;
        // Kept when the window changes size, with what was typed
        final String typed = search == null ? "" : search.getValue();
        search = new EditBox(font, x, first, inside, ROW, hint);
        search.setMaxLength(LONGEST);
        search.setValue(typed);
        search.setHint(hint.copy().withColor(GRAY));
        search.setResponder(text -> {
            list.setScrollAmount(0);
            show();
        });
        list = new PickList(minecraft, x, first + ROW + GAP, inside, last - first - ROW - 2 * GAP - 14);
        addRenderableWidget(search);
        addRenderableWidget(list);
        final int wide = other == null ? inside : (inside - GAP) / 2;
        if (other != null) {
            addRenderableWidget(Button.builder(other, button -> pickOther.run()).bounds(x, last, wide, ROW).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose()).bounds(x + inside - wide, last, wide, ROW).build());
        show();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    void show() {
        final List<PickList.Line> found = lines.apply(search.getValue().strip());
        list.note = found.isEmpty() ? Component.translatable("betterpvp-build.pick.none") : null;
        list.show(found);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        if (foot != null) {
            graphics.text(font, foot, left + PADDING, top + panelHeight - PADDING - ROW - GAP - 9, GRAY);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
