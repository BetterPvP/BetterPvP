package me.mykindos.betterpvp.core.scene.display;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.format.Animation;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.SceneObject;
import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.jetbrains.annotations.NotNull;

/**
 * A {@link SceneObject} that is nothing but a model: no behaviours, no interaction, no factory.
 * <p>
 * {@link me.mykindos.betterpvp.core.scene.prop.ModeledProp} covers a modeled thing that lives in the world and is
 * spawned through a factory. This covers a modeled thing something else owns and positions, such as an indicator.
 */
public class SceneModelDisplay extends SceneObject {

    private final Models models;
    private final String modelId;
    private final String idleAnimation;
    private final double scale;

    /** @param idleAnimation the clip the model loops */
    public SceneModelDisplay(@NotNull Models models, @NotNull String modelId, @NotNull String idleAnimation, double scale) {
        this.models = models;
        this.modelId = modelId;
        this.idleAnimation = idleAnimation;
        this.scale = scale;
    }

    /**
     * Lights the model from itself rather than from the block it happens to be standing in, so it reads the same in a
     * ship's hold at night as it does on deck at noon. It leaves the clicks to whatever it hangs over.
     */
    @Override
    protected void onInit() {
        final ShownModel model = models.wear(getEntity(), modelId);
        model.setSize((float) scale);
        model.setAct(Act.IDLE, Play.builder().animation(idleAnimation).loop(Animation.Loop.LOOP).build());
        model.setLight(new Display.Brightness(15, 15));
        model.setGlow(Color.WHITE);
        model.setShadow(false);
        model.setHitboxUsed(false);
        model.setClickable(false);
    }
}
