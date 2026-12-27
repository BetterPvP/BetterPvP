package me.mykindos.betterpvp.core.tips.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.tips.TipEvent;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

/**
 * {@code /tip [amount]} shows the executor up to 20 tips.
 */
@Singleton
public class TipCommand extends BrigadierCommand {

    private final CommandArgument<Integer> amount = CommandArgument.of("amount", () -> IntegerArgumentType.integer(1));

    private static final int MAX_TIPS = 20;

    private final Core core;

    @Inject
    public TipCommand(ClientManager clientManager, Core core) {
        super(clientManager, "tip", "core.command.tip.description");
        this.core = core;
        getAliases().add("tips");
        playerOnly(input -> sendTips(input, 1));
        playerOnly(input -> sendTips(input, input.get(amount)), amount);
    }

    private void sendTips(PlayerInput input, int amount) {
        final Player player = input.player();
        if (amount > MAX_TIPS) {
            UtilMessage.message(player, "core.prefix.command", "core.command.tip.limit");
            return;
        }
        final Gamer gamer = input.client().getGamer();
        for (int i = 0; i < amount; i++) {
            UtilServer.runTaskAsync(core, () -> UtilServer.callEvent(new TipEvent(player, gamer)));
        }
    }
}
