package me.mykindos.betterpvp.buildmod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import me.mykindos.betterpvp.buildmod.protocol.Effects;
import me.mykindos.betterpvp.buildmod.protocol.FindEffects;
import me.mykindos.betterpvp.buildmod.protocol.FindModelMotion;
import me.mykindos.betterpvp.buildmod.protocol.ModelMotion;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.jetbrains.annotations.Nullable;

/** How models move, as the build server works it out with Golem. The looks of their bones are in the resource pack. */
final class ModelMotions {

    /** Golem's list of what its pack has. */
    private static final Identifier LIST = Identifier.fromNamespaceAndPath("golem", "models.json");
    /** Whoever scrolls past hundreds only gets those where they stop. */
    private static final int MOST_ASKED = 16;

    private final Map<FindModelMotion, ModelFigure> figures = new HashMap<>();
    private final Set<FindModelMotion> asked = new HashSet<>();
    /** The size of every bone, by model. */
    private Map<String, Map<String, Float>> sizes = Map.of();
    private Set<String> effects = Set.of();

    /** The models and the pack can be others by the time that a menu opens again. */
    void start() {
        clear();
        sizes = readSizes();
        ClientPlayNetworking.send(BuildPayload.of(new FindEffects()));
    }

    void clear() {
        figures.clear();
        asked.clear();
        sizes = Map.of();
        effects = Set.of();
    }

    private static Map<String, Map<String, Float>> readSizes() {
        final Optional<Resource> list = Minecraft.getInstance().getResourceManager().getResource(LIST);
        if (list.isEmpty()) {
            return Map.of();
        }
        try (Reader reader = list.get().openAsReader()) {
            final Map<String, Map<String, Float>> sizes = new HashMap<>();
            final JsonObject models = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("models");
            models.entrySet().forEach(model -> {
                final Map<String, Float> bones = new HashMap<>();
                model.getValue().getAsJsonObject().entrySet().forEach(bone -> bones.put(bone.getKey(), bone.getValue().getAsFloat()));
                sizes.put(model.getKey(), bones);
            });
            return sizes;
        } catch (IOException | JsonParseException | IllegalStateException | NullPointerException broken) {
            // Any pack can have a file with this name
            return Map.of();
        }
    }

    /** Null until the server has answered. */
    @Nullable ModelFigure find(String model, @Nullable String animation) {
        final FindModelMotion wanted = new FindModelMotion(model, animation);
        final ModelFigure figure = figures.get(wanted);
        if (figure == null && asked.size() < MOST_ASKED && asked.add(wanted)) {
            ClientPlayNetworking.send(BuildPayload.of(wanted));
        }
        return figure;
    }

    void show(ModelMotion sent) {
        // Only what was asked for, since any server can send one
        if (asked.remove(new FindModelMotion(sent.getModel(), sent.getAnimation()))) {
            final Map<String, Float> bones = sent.getBones() == null || sent.getBones().stream().anyMatch(Objects::isNull) ? Map.of() : sizes.getOrDefault(sent.getModel(), Map.of());
            final ModelMotion still = new ModelMotion(sent.getModel(), sent.getAnimation(), 0, 1, List.of(), "");
            figures.put(new FindModelMotion(sent.getModel(), sent.getAnimation()), sent.unpack().filter(numbers -> !bones.isEmpty())
                    .map(numbers -> new ModelFigure(sent, numbers, bones, null)).orElseGet(() -> new ModelFigure(still, new float[0], Map.of(), null)));
        }
    }

    void show(Effects sent) {
        if (sent.getModels() != null) {
            effects = new HashSet<>(sent.getModels());
        }
    }

    /** Whether a model shows nothing until an animation plays. */
    boolean isEffect(String model) {
        return effects.contains(model);
    }
}
