package me.mykindos.betterpvp.core.scene.npc;

import dev.brauw.golem.api.ShownModel;
import lombok.Getter;
import me.mykindos.betterpvp.core.scene.HasModels;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An NPC that looks like a model. Dress it with {@link #wear} from {@link #onInit()} or a decorator, since both run
 * again each time its body spawns.
 */
@Getter
public class ModeledNPC extends NPC implements HasModels {

    /** How this NPC sounds, or null for one that says nothing. Follows what it wears last. */
    private @Nullable NpcVoice voice;

    public ModeledNPC(SceneObjectFactory factory) {
        super(factory);
    }

    @Override
    public @NotNull ShownModel wear(@NotNull String model) {
        voice = NpcVoice.ofModel(model);
        return HasModels.super.wear(model);
    }

    @Override
    public @NotNull ShownModel wear(@NotNull String model, @NotNull String skin) {
        voice = NpcVoice.ofSkin(skin);
        return HasModels.super.wear(model, skin);
    }

    /** Gives this NPC the voice of {@code skin}, for a skin put on a model it already wears. */
    public void speakAs(@NotNull String skin) {
        voice = NpcVoice.ofSkin(skin);
    }
}
