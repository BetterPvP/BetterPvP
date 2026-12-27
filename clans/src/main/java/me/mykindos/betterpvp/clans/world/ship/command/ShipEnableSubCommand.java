package me.mykindos.betterpvp.clans.world.ship.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.List;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /ship enable <berth|*>} moors a disabled vessel again, cancelling any timer that would have done it.
 */
@Singleton
@BrigadierSubCommand(ShipCommand.class)
public class ShipEnableSubCommand extends BrigadierCommand {

    private final CommandArgument<String> berth;

    private final ShipService ships;

    @Inject
    public ShipEnableSubCommand(ClientManager clientManager, @NotNull ShipService ships) {
        super(clientManager, "enable", "clans.command.ship.enable.description");
        this.ships = ships;
        this.berth = BerthArgument.berth(ships);
        playerOnly(input -> enable(input, BerthArgument.ALL), literal(BerthArgument.ALL));
        playerOnly(input -> enable(input, input.get(berth)), berth);
    }

    private void enable(PlayerInput input, String berth) {
        final Player player = input.player();
        final List<String> berthIds = BerthArgument.resolve(player, ships, berth);
        if (berthIds.isEmpty()) {
            return;
        }
        ships.enable(player.getWorld(), berthIds);
        UtilMessage.message(player, "clans.prefix.ships", Translations.component("clans.command.ship.enable.success",
                Component.text(berthIds.size(), NamedTextColor.YELLOW)).color(NamedTextColor.GREEN));
    }
}
