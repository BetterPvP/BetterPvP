package me.mykindos.betterpvp.core.item.impl.cannon.event;

import lombok.Getter;
import me.mykindos.betterpvp.core.framework.events.CustomCancellableEvent;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonProp;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Called when a player fuses a cannon {@link CannonProp}.
 */
@Getter
public class CannonFuseEvent extends CustomCancellableEvent {

    private final @NotNull CannonProp cannon;
    private final @NotNull Player player;

    public CannonFuseEvent(@NotNull CannonProp cannon, @NotNull Player player) {
        this.cannon = cannon;
        this.player = player;
    }
}
