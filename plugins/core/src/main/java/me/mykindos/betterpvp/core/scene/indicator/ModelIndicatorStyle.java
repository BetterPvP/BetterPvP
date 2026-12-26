package me.mykindos.betterpvp.core.scene.indicator;

import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.scene.display.SceneModelDisplay;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.jetbrains.annotations.NotNull;

/**
 * An indicator drawn as a model, looping an idle clip — so the marker's own animation is its motion and
 * nothing has to move it about to make it look alive.
 */
public class ModelIndicatorStyle implements IndicatorStyle {

    private final Models models;
    private final String modelId;
    private final String idleAnimation;
    private final double scale;

    public ModelIndicatorStyle(@NotNull Models models, @NotNull String modelId, @NotNull String idleAnimation, double scale) {
        this.models = models;
        this.modelId = modelId;
        this.idleAnimation = idleAnimation;
        this.scale = scale;
    }

    @Override
    public @NotNull SceneObject create(@NotNull Location at) {
        // Players only ever get the model, and whoever may not see the pig doesn't get that either. So an indicator's
        // visibility filter works on the pig.
        final Entity base = at.getWorld().spawn(at, Pig.class, spawned -> {
            spawned.setAI(false);
            spawned.setInvulnerable(true);
            spawned.setCollidable(false);
            spawned.setPersistent(false);
            spawned.setInvisible(true);
            spawned.setSilent(true);
        });

        final SceneModelDisplay display = new SceneModelDisplay(models, modelId, idleAnimation, scale);
        display.init(base);
        return display;
    }
}
