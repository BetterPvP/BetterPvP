package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import lombok.Getter;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Fills in a datapoint. The server checks it once more, and what it doesn't like shows here. */
final class DatapointScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    private static final int LONGEST_NAME = 64;
    private static final int LONGEST_VALUE = 256;

    private final DatapointTools tools;
    private final DatapointPicks picks;
    @Getter
    private final DatapointDraft draft;
    private DatapointForm form;
    private Button save;
    /** Null for a datapoint that can't become a model. */
    private @Nullable Button turn;
    /** What the server said is wrong, and with which property. */
    private @Nullable String problem;
    private @Nullable String wrong;
    private boolean saving;
    /** Whether it is the one in the hand, which has no place yet and keeps every change at once. */
    private boolean inHand;
    /** Deleting takes a second click. */
    private boolean sure;

    DatapointScreen(DatapointTools tools, DatapointDraft draft) {
        super(Component.translatable("betterpvp-build.shape." + (draft.isModel() ? "model" : draft.getShape().name().toLowerCase(Locale.ROOT))), 338, 312);
        this.tools = tools;
        this.draft = draft;
        this.picks = new DatapointPicks(this, tools, draft);
    }

    static DatapointScreen ofHand(DatapointTools tools, DatapointDraft hand) {
        final DatapointScreen screen = new DatapointScreen(tools, hand);
        screen.inHand = true;
        return screen;
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = top + HEADER + 9;
        final int last = top + panelHeight - PADDING - ROW;
        final double scrolled = form == null ? 0 : form.scrollAmount();
        form = new DatapointForm(minecraft, x, first, inside, last - first - GAP - 14);
        addRenderableWidget(form);
        save = Button.builder(Component.empty(), button -> {
            if (inHand) {
                onClose();
            } else {
                save();
            }
        }).build();
        final List<Button> buttons = new ArrayList<>(List.of(save));
        if (!inHand && draft.getId() != null) {
            buttons.add(Button.builder(Component.translatable("betterpvp-build.datapoint.move"), button -> tools.move(draft)).build());
            buttons.add(Button.builder(Component.translatable("betterpvp-build.datapoint." + (sure ? "delete-sure" : "delete")), button -> delete()).build());
        }
        if (!inHand) {
            buttons.add(Button.builder(Component.translatable("betterpvp-build.cancel"), button -> onClose()).build());
        }
        for (int index = 0; index < buttons.size(); index++) {
            final int start = x + (inside + GAP) * index / buttons.size();
            buttons.get(index).setRectangle(x + (inside + GAP) * (index + 1) / buttons.size() - GAP - start, ROW, start, last);
            addRenderableWidget(buttons.get(index));
        }
        fill();
        form.setScrollAmount(scrolled);
    }

    private void fill() {
        final List<DatapointForm.Row> rows = new ArrayList<>();
        final DatapointType type = draft.getType();
        final Component typeLabel = Component.translatable("betterpvp-build.datapoint.type");
        rows.add(new DatapointForm.Row(typeLabel, WHITE, List.of(new ValueButton(DatapointForm.FIELD, ROW, typeLabel,
                () -> type == null ? Component.translatable("betterpvp-build.datapoint.no-type").getString() : type.getName(), this::pickType))));
        if (type == null) {
            final Component name = Component.translatable("betterpvp-build.new.name");
            rows.add(new DatapointForm.Row(name, WHITE, List.of(textField(name, draft.getName(), LONGEST_NAME, draft::rename))));
        }
        final List<DatapointProperty> required = draft.required();
        if (!required.isEmpty()) {
            rows.add(new DatapointForm.Row(Component.translatable("betterpvp-build.datapoint.required"), CREAM, List.of()));
            required.forEach(property -> rows.add(new DatapointForm.Row(Component.literal(property.getName()), colorOf(property.getKey()),
                    List.of(field(property.getKey(), DatapointForm.FIELD)))));
        }
        rows.add(new DatapointForm.Row(Component.translatable("betterpvp-build.datapoint.optional"), CREAM, List.of()));
        // A model has few enough to show them all
        final List<String> optional = draft.isModel() ? type.getProperties().stream().filter(property -> !property.isRequired()).map(DatapointProperty::getKey).toList()
                : draft.extras();
        for (String key : optional) {
            rows.add(new DatapointForm.Row(Component.literal(draft.find(key).map(DatapointProperty::getName).orElse(key)), colorOf(key), List.of(
                    field(key, DatapointForm.FIELD - ROW - 4), new ChoiceButton(0, 0, ROW, ROW, Component.literal("x"), false, () -> {
                        draft.getProperties().remove(key);
                        rebuildWidgets();
                    }))));
        }
        if (!draft.isModel()) {
            final Component add = Component.translatable("betterpvp-build.datapoint.add");
            rows.add(new DatapointForm.Row(Component.empty(), WHITE, List.of(Button.builder(add, button -> minecraft.gui.setScreen(picks.properties()))
                    .size(DatapointForm.FIELD, ROW).build())));
        }
        turn = draft.getSaved() == null || !draft.getSaved().canBecomeModel() ? null
                : Button.builder(Component.translatable("betterpvp-build.datapoint.turn"), button -> tools.turnIntoModels(draft.getId())).size(DatapointForm.FIELD, ROW).build();
        if (turn != null) {
            rows.add(new DatapointForm.Row(Component.empty(), WHITE, List.of(turn)));
        }
        form.replaceEntries(rows);
        update();
    }

    private int colorOf(String key) {
        return key.equals(wrong) ? ORANGE : WHITE;
    }

    private AbstractWidget field(String key, int width) {
        final DatapointProperty property = draft.find(key).orElse(null);
        final Component label = Component.literal(property == null ? key : property.getName());
        if (property != null && DatapointPicks.isPicked(property)) {
            return new ValueButton(width, ROW, label, () -> draft.getProperties().getOrDefault(key, ""), () -> minecraft.gui.setScreen(picks.values(property)));
        }
        if (property != null && property.getKind() == DatapointProperty.Kind.FLAG) {
            // It is on by being there
            return new ChoiceButton(0, 0, width, ROW, Component.translatable("betterpvp-build.datapoint.on"), true, () -> {
                draft.getProperties().put(key, "");
                update();
            });
        }
        final EditBox field = textField(label, draft.getProperties().getOrDefault(key, ""), LONGEST_VALUE, text -> {
            if (text.isBlank() && draft.isModel()) {
                draft.getProperties().remove(key);
            } else {
                draft.getProperties().put(key, text);
            }
        });
        if (property != null && property.getKind() == DatapointProperty.Kind.NUMBER && draft.isModel()) {
            field.setHint(Component.literal("1").withColor(GRAY));
        }
        field.setWidth(width);
        return field;
    }

    private EditBox textField(Component label, String value, int longest, Consumer<String> typed) {
        final EditBox field = new EditBox(font, 0, 0, DatapointForm.FIELD, ROW, label);
        field.setMaxLength(longest);
        field.setValue(value);
        // Set after the value, since filling the field in isn't typing
        field.setResponder(text -> {
            typed.accept(text);
            update();
        });
        return field;
    }

    private void update() {
        final int left = draft.left();
        save.active = left == 0 && !saving;
        if (turn != null) {
            // The server turns what is saved
            turn.active = draft.toMessage().equals(draft.getSaved());
        }
        save.setMessage(left == 0 ? inHand ? CommonComponents.GUI_DONE : Component.translatable("betterpvp-build.datapoint.save") : Component.translatable("betterpvp-build.datapoint.left", left));
    }

    void pickType() {
        minecraft.gui.setScreen(picks.types());
    }

    void save() {
        saving = true;
        problem = null;
        wrong = null;
        tools.save(this, draft);
        if (save != null) {
            update();
        }
    }

    /** The server didn't save it. */
    void refuse(String problem, @Nullable String wrong) {
        this.saving = false;
        this.problem = problem;
        this.wrong = wrong;
        if (form != null) {
            rebuildWidgets();
        }
    }

    private void delete() {
        if (sure) {
            tools.delete(draft);
        } else {
            sure = true;
            rebuildWidgets();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        if (problem != null) {
            graphics.centeredText(font, font.plainSubstrByWidth(problem, panelWidth - 2 * PADDING), left + panelWidth / 2, top + panelHeight - PADDING - ROW - GAP - 9, ORANGE);
        }
    }
}
