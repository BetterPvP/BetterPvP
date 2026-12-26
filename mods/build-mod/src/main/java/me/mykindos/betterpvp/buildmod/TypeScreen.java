package me.mykindos.betterpvp.buildmod;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import lombok.Getter;
import me.mykindos.betterpvp.datapoint.DatapointType;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Every type that a shape can have on one page. Typing leaves what matches, and Enter takes the first of those. */
final class TypeScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    private static final int SEARCH = 110;
    private static final int LONGEST = 64;

    @Getter
    private final @Nullable Screen parent;
    private final List<DatapointType> types;
    private final List<DatapointType> missing;
    /** Whether a datapoint without a type is a choice as well. */
    private final boolean canBeNone;
    private final Consumer<@Nullable DatapointType> pick;
    private EditBox search;
    private TypeGrid grid;
    private @Nullable DatapointType first;

    TypeScreen(@Nullable Screen parent, Component title, List<DatapointType> types, List<DatapointType> missing, boolean canBeNone, Consumer<@Nullable DatapointType> pick) {
        super(title, 632, 352);
        this.parent = parent;
        this.types = types.stream().sorted(Comparator.comparing(DatapointType::getName, String.CASE_INSENSITIVE_ORDER)).toList();
        this.missing = missing;
        this.canBeNone = canBeNone;
        this.pick = pick;
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int start = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;
        // Kept when the window changes size
        final String typed = search == null ? "" : search.getValue();
        final Component hint = Component.translatable("betterpvp-build.builds.search");
        search = new EditBox(font, x + inside - SEARCH, top + 6, SEARCH, 16, hint);
        search.setMaxLength(LONGEST);
        search.setValue(typed);
        search.setHint(hint.copy().withColor(GRAY));
        search.setResponder(text -> {
            grid.setScrollAmount(0);
            show();
        });
        grid = new TypeGrid(x, start, inside, last - start - GAP, missing, pick);
        addRenderableWidget(search);
        addRenderableWidget(grid);
        final int wide = canBeNone ? (inside - GAP) / 2 : inside;
        if (canBeNone) {
            addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.datapoint.no-type"), button -> pick.accept(null)).bounds(x, last, wide, ROW).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose()).bounds(x + inside - wide, last, wide, ROW).build());
        show();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    private void show() {
        final String typed = search.getValue().strip();
        final List<DatapointType> found = types.stream().filter(type -> DatapointPicks.matches(type.getName() + " " + type.getGroup(), typed)).toList();
        // What starts with it is meant more often
        first = typed.isEmpty() ? null : found.stream().filter(type -> type.getName().toLowerCase(Locale.ROOT).startsWith(typed.toLowerCase(Locale.ROOT)))
                .findFirst().orElse(found.isEmpty() ? null : found.getFirst());
        grid.show(found, first);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation() && getFocused() == search && first != null) {
            pick.accept(first);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
