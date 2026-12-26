package me.mykindos.betterpvp.core.models;

import com.google.common.collect.Sets;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.format.Bone;
import lombok.Value;
import me.mykindos.betterpvp.placedmodel.ModelColors;
import org.bukkit.Color;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a model is tinted: one colour for the whole thing, a colour per bone, or both.
 * <p>
 * Written as a comma-separated list of {@code <colour>} and {@code <bone>=<colour>} entries. A bare colour is the
 * default every bone takes; a named bone overrides it. So a lantern whose flame should stay warm while its frame goes
 * verdigris is {@code 66aa88,flame=ffdd66} — the common case stays one word, and the exception is written where the
 * exception is.
 * <p>
 * Each colour is hex ({@code #ff8800} or {@code ff8800}) or one of the sixteen vanilla colour names, resolved through
 * Adventure rather than a table here so what a builder types matches colours everywhere else.
 */
@Value
public class ModelTint {

    /** Applied to every bone with no entry of its own; null leaves those bones alone. */
    @Nullable Color overall;

    /** Bone id (lower-cased) to colour. */
    @NotNull Map<String, Color> byBone;

    /**
     * @param spec the tag value, e.g. {@code "ff8800"}, {@code "head=black,body=red"}, {@code "808080,head=white"}
     * @return the tint, or empty if {@code spec} is blank or any entry is not a colour
     */
    public static @NotNull Optional<ModelTint> parse(@NotNull String spec) {
        return ModelColors.parse(spec).map(colors -> new ModelTint(colors.getOverall(), colors.getByBone()));
    }

    /**
     * Tints {@code model}. Bones without cubes draw nothing, so they can't be tinted.
     *
     * @return the bone names this tint named that the model has no bone with cubes for — worth reporting, since a
     * mistyped bone is otherwise a prop that simply keeps its old colour
     */
    public @NotNull Set<String> apply(@NotNull ShownModel model) {
        if (overall != null) {
            model.setColour(overall);
        }
        final Map<String, String> drawn = model.getModel().allBones()
                .filter(bone -> !bone.getCubes().isEmpty())
                .collect(Collectors.toMap(bone -> bone.getId().toLowerCase(Locale.ROOT), Bone::getId, (first, second) -> first));
        byBone.forEach((bone, color) -> {
            if (drawn.containsKey(bone)) {
                model.setColour(drawn.get(bone), color);
            }
        });
        return Sets.difference(byBone.keySet(), drawn.keySet());
    }
}
