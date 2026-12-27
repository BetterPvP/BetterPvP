package me.mykindos.betterpvp.progression.booster.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.progression.booster.BoosterManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Shows how long the executor's profession experience booster has left.
 */
@Singleton
public class BoosterCommand extends BrigadierCommand {

    private final BoosterManager boosterManager;

    @Inject
    public BoosterCommand(ClientManager clientManager, BoosterManager boosterManager) {
        super(clientManager, "booster", "progression.command.booster.description");
        this.boosterManager = boosterManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final long remaining = boosterManager.getRemainingTime(player.getUniqueId());
        if (remaining <= 0) {
            UtilMessage.message(player, "core.prefix.booster", "progression.booster.none-active");
        } else {
            UtilMessage.message(player, "core.prefix.booster", "progression.booster.remaining",
                    Component.text(UtilTime.getTime(remaining, 1), NamedTextColor.GREEN));
        }
    }
}
