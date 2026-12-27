package me.mykindos.betterpvp.clans.world.discovery;

import dev.brauw.golem.api.ShownModel;
import lombok.Getter;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.prop.ModeledProp;
import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One of the two levers flanking a ship's helm: the thing a crewman physically holds to turn the vessel.
 * <p>
 * Deliberately not an {@link me.mykindos.betterpvp.core.scene.prop.InteractiveProp}. Being an
 * {@link me.mykindos.betterpvp.core.utilities.model.Actor} makes {@code SceneInteractListener} suppress block placement
 * and item use for anyone merely <em>looking</em> at it from within interaction range, which on a deck people fight and
 * move on would be miserable. Clicks are resolved instead through {@link SteeringService}'s own entity index, exactly
 * as a cannon resolves its own.
 */
@Getter
public class SteerControl extends ModeledProp {

    private static final String MODEL = "steer_control";

    /** The bone that shows which way this control is asking the ship to go. */
    private static final String ARROW_BONE = "arrow";

    private final SteerSide side;
    private @Nullable ShownModel model;

    /** What the arrow is currently tinted, so an unchanged colour is not re-applied every tick. */
    private @Nullable Color arrowTint;

    public SteerControl(@NotNull SceneObjectFactory factory, @NotNull SteerSide side) {
        super(factory);
        this.side = side;
    }

    @Override
    protected void onInit() {
        super.onInit();
        model = wear(MODEL);
        model.setLight(new Display.Brightness(15, 15));
        model.setDistance(512);
        arrowTint = null;
    }

    /** Colours the arrow. A repeat of the colour already showing is dropped rather than re-sent. */
    public void tintArrow(@NotNull Color color) {
        if (model == null || color.equals(arrowTint)) {
            return;
        }

        model.setColour(ARROW_BONE, color);
        arrowTint = color;
    }
}
