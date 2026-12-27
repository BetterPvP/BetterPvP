package me.mykindos.betterpvp.clans.world.ship.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.LongArgumentType;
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
 * {@code /ship disable <berth|*> [minutes]} un-moors a vessel and hands its blocks back, so the dock underneath shows
 * as the builder made it. Without minutes it stays off until {@code /ship enable}.
 */
@Singleton
@BrigadierSubCommand(ShipCommand.class)
public class ShipDisableSubCommand extends BrigadierCommand {

    private final CommandArgument<Long> minutes = CommandArgument.of("minutes", () -> LongArgumentType.longArg(1));
    private final CommandArgument<String> berth;

    private final ShipService ships;

    @Inject
    public ShipDisableSubCommand(ClientManager clientManager, @NotNull ShipService ships) {
        super(clientManager, "disable", "clans.command.ship.disable.description");
        this.ships = ships;
        this.berth = BerthArgument.berth(ships);
        playerOnly(input -> disable(input, BerthArgument.ALL, 0), literal(BerthArgument.ALL));
        playerOnly(input -> disable(input, BerthArgument.ALL, input.get(minutes)), literal(BerthArgument.ALL), minutes);
        playerOnly(input -> disable(input, input.get(berth), 0), berth);
        playerOnly(input -> disable(input, input.get(berth), input.get(minutes)), berth, minutes);
    }

    /**
     * @param minutes how long the ship stays off, or 0 to leave it off until re-enabled
     */
    private void disable(PlayerInput input, String berth, long minutes) {
        final Player player = input.player();
        final List<String> berthIds = BerthArgument.resolve(player, ships, berth);
        if (berthIds.isEmpty()) {
            return;
        }
        ships.disable(player.getWorld(), berthIds, minutes * 60_000L);
        final Component count = Component.text(berthIds.size(), NamedTextColor.YELLOW);
        UtilMessage.message(player, "clans.prefix.ships", minutes > 0
                ? Translations.component("clans.command.ship.disable.success-timed", count, Component.text(minutes)).color(NamedTextColor.GREEN)
                : Translations.component("clans.command.ship.disable.success", count).color(NamedTextColor.GREEN));
    }
}
