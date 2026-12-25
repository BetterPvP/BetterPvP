package me.mykindos.betterpvp.champions.item.ability;

import dev.brauw.golem.api.ShownModel;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Shows a Golem model where the actor is for a moment, such as the arc of a slash.
 */
@Getter
@Setter
public class VFXInteraction extends AbstractInteraction {

    @Getter(AccessLevel.NONE)
    private @NotNull BiFunction<@NotNull InteractionActor, @NotNull InteractionContext, @NotNull Location> locationMutator =
            (actor, context) -> actor.getLocation();

    private final String modelId;
    private final long tickTimeout;
    private final Champions champions;
    @Getter(AccessLevel.NONE)
    private final Models models;
    @Getter(AccessLevel.NONE)
    private Consumer<ShownModel> modelConsumer = model -> {};

    public VFXInteraction(Champions champions, Models models, String modelId, long tickTimeout) {
        super("vfx");
        this.champions = champions;
        this.models = models;
        this.modelId = modelId;
        this.tickTimeout = tickTimeout;
    }

    @Override
    protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context, @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
        final ShownModel model = models.place(modelId, locationMutator.apply(actor, context));
        model.setLight(new Display.Brightness(15, 15));
        model.setDistance(60);
        modelConsumer.accept(model);
        UtilServer.runTaskLater(champions, model::remove, tickTimeout);

        return InteractionResult.Success.ADVANCE;
    }
}
