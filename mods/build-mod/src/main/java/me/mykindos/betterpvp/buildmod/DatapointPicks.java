package me.mykindos.betterpvp.buildmod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.PickList.Line;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The lists that a {@link DatapointScreen} opens. */
@RequiredArgsConstructor
final class DatapointPicks {

    private static final Set<Kind> ON_SERVER = Set.of(Kind.MATERIAL, Kind.PARTICLE, Kind.MAP_ICON, Kind.MODEL, Kind.STRUCTURE);
    /** What the server takes as the key of a property. */
    private static final Pattern KEY = Pattern.compile("[^\\p{C}\\s:]{1,64}");

    private final DatapointScreen screen;
    private final DatapointTools tools;
    private final DatapointDraft draft;

    /** Whether a value comes from a list instead of the keyboard. */
    static boolean isPicked(DatapointProperty property) {
        return property.getChoices() != null || property.getKind() == Kind.DATAPOINT || property.getKind() == Kind.ANIMATION || ON_SERVER.contains(property.getKind());
    }

    private static Component text(String key, Object... words) {
        return Component.translatable("betterpvp-build." + key, words);
    }

    private static void back(DatapointScreen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    TypeScreen types() {
        final List<DatapointType> fitting = tools.getView().typesFor(draft.getShape()).stream().filter(draft::canBecome).toList();
        return new TypeScreen(screen, screen.getTitle(), fitting, tools.getView().missing(), draft.canBecome(null), type -> {
            draft.become(type);
            back(screen);
        });
    }

    /** Every word that was typed has to be in there. */
    static boolean matches(String text, String search) {
        final String lower = text.toLowerCase(Locale.ROOT);
        return Stream.of(search.toLowerCase(Locale.ROOT).split("\\s+")).allMatch(lower::contains);
    }

    /** The properties that can still be added. A name that isn't one of them makes a property of the builder's own. */
    PickScreen properties() {
        return new PickScreen(screen, text("datapoint.add"), text("pick.property"), search -> {
            final List<Line> lines = new ArrayList<>(draft.offered().stream().filter(property -> matches(property.getName() + " " + property.getKey(), search))
                    .map(property -> new Line(property.getName(), property.getDescription() == null ? "" : property.getDescription(), () -> add(property.getKey()))).toList());
            final String own = search.replace(' ', '_');
            if (KEY.matcher(own).matches() && draft.find(own).isEmpty() && !draft.getProperties().containsKey(own)) {
                lines.add(Line.heading("pick.own"));
                lines.add(new Line(own, "", () -> add(own)));
            }
            return lines;
        });
    }

    private void add(String key) {
        draft.getProperties().put(key, "");
        back(screen);
    }

    PickScreen values(DatapointProperty property) {
        tools.forgetChoices();
        return new PickScreen(screen, Component.literal(property.getName()), text("builds.search"), search -> {
            if (property.getKind() == Kind.ANIMATION) {
                final List<String> animations = tools.animationsOf(draft.getProperties().getOrDefault("model", ""));
                // Without a plugin that draws models, the server knows none
                return animations.isEmpty() && !search.isEmpty() ? List.of(line(property, search))
                        : animations.stream().filter(value -> matches(value, search)).map(value -> line(property, value)).toList();
            }
            if (!ON_SERVER.contains(property.getKind())) {
                final List<String> values = property.getChoices() != null ? property.getChoices() : tools.getView().idsOf(property.getTarget());
                return values.stream().filter(value -> matches(value, search)).map(value -> line(property, value)).toList();
            }
            final Choices known = tools.choices(draft.getType(), property, search);
            if (known.getValues().isEmpty() && !search.isEmpty()) {
                // The server doesn't know every name when it can't read the asset store, and then takes any
                return List.of(line(property, search));
            }
            return known.getValues().stream().map(value -> line(property, value)).toList();
        });
    }

    private Line line(DatapointProperty property, String value) {
        return new Line(value, "", () -> {
            draft.getProperties().put(property.getKey(), value);
            back(screen);
        });
    }
}
