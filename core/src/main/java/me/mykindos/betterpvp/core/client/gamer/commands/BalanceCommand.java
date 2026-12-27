package me.mykindos.betterpvp.core.client.gamer.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.UUID;
import java.util.function.BiConsumer;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /balance} shows the executor's balance. Its {@code give}, {@code set} and {@code get} subcommands change or
 * read another player's.
 */
@CustomLog
@Singleton
public class BalanceCommand extends BrigadierCommand {

    private static final String ECONOMY_PREFIX = "core.prefix.economy";
    private static final CommandArgument<String> TARGET = CommandArgument.of("player", BPvPArgumentTypes::playerName);

    @Inject
    public BalanceCommand(ClientManager clientManager) {
        super(clientManager, "balance", "core.command.balance.description");
        getAliases().add("bal");
        getAliases().add("money");
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Gamer gamer = input.client().getGamer();
        final int balance = (Integer) gamer.getProperty(GamerProperty.BALANCE).orElse(0);
        UtilMessage.message(input.player(), ECONOMY_PREFIX, "core.command.balance.view", money(balance));
    }

    private static Component money(int amount) {
        return Component.text("$" + String.format("%,d", amount), NamedTextColor.GREEN);
    }

    /**
     * Looks up a player by name, online or not, telling the sender when there is no such player.
     */
    private static void withTarget(ClientManager clientManager, CommandSender sender, String name, BiConsumer<Client, Gamer> action) {
        clientManager.search(sender).offline(name).thenAcceptAsync(target -> {
            if (target.isEmpty()) {
                UtilMessage.message(sender, ECONOMY_PREFIX, "core.command.balance.player_not_found",
                        Component.text(name, NamedTextColor.YELLOW));
                return;
            }
            action.accept(target.get(), target.get().getGamer());
        });
    }

    /**
     * {@code /balance give <player> <amount>} adds to a player's balance and tells them who paid them.
     */
    @Singleton
    @BrigadierSubCommand(BalanceCommand.class)
    public static class GiveBalanceSubCommand extends BrigadierCommand {

        private final CommandArgument<Integer> amount = CommandArgument.of("amount", IntegerArgumentType::integer);

        @Inject
        public GiveBalanceSubCommand(ClientManager clientManager) {
            super(clientManager, "give", "core.command.give-balance.description");
            anySender(this::run, TARGET, amount);
        }

        private void run(CommandInput input) {
            final CommandSender sender = input.sender();
            final int amount = input.get(this.amount);
            withTarget(clientManager, sender, input.get(TARGET), (target, gamer) -> {
                gamer.saveProperty(GamerProperty.BALANCE, gamer.getBalance() + amount);
                UtilMessage.message(sender, ECONOMY_PREFIX, "core.command.balance.give.success",
                        Component.text(target.getName(), NamedTextColor.YELLOW), money(amount));
                final Player targetPlayer = Bukkit.getPlayer(UUID.fromString(gamer.getUuid()));
                if (targetPlayer != null) {
                    UtilMessage.message(targetPlayer, ECONOMY_PREFIX, "core.command.balance.pay.received",
                            money(amount), Component.text(sender.getName(), NamedTextColor.YELLOW));
                }
                log.info("{} gave {} ${}", sender.getName(), target.getName(), amount).submit();
            });
        }
    }

    /**
     * {@code /balance set <player> <amount>} sets a player's balance.
     */
    @Singleton
    @BrigadierSubCommand(BalanceCommand.class)
    public static class SetBalanceSubCommand extends BrigadierCommand {

        private final CommandArgument<Integer> amount = CommandArgument.of("amount", IntegerArgumentType::integer);

        @Inject
        public SetBalanceSubCommand(ClientManager clientManager) {
            super(clientManager, "set", "core.command.set-balance.description");
            anySender(this::run, TARGET, amount);
        }

        private void run(CommandInput input) {
            final CommandSender sender = input.sender();
            final int amount = input.get(this.amount);
            withTarget(clientManager, sender, input.get(TARGET), (target, gamer) -> {
                gamer.saveProperty(GamerProperty.BALANCE, amount);
                UtilMessage.message(sender, ECONOMY_PREFIX, "core.command.balance.set.success",
                        Component.text(target.getName(), NamedTextColor.YELLOW), money(amount));
                log.info("{} set {}'s balance to ${}", sender.getName(), target.getName(), amount).submit();
            });
        }
    }

    /**
     * {@code /balance get <player>} shows a player's balance.
     */
    @Singleton
    @BrigadierSubCommand(BalanceCommand.class)
    public static class GetBalanceSubCommand extends BrigadierCommand {

        @Inject
        public GetBalanceSubCommand(ClientManager clientManager) {
            super(clientManager, "get", "core.command.get-balance.description");
            anySender(this::run, TARGET);
        }

        private void run(CommandInput input) {
            final CommandSender sender = input.sender();
            withTarget(clientManager, sender, input.get(TARGET), (target, gamer) ->
                    UtilMessage.message(sender, ECONOMY_PREFIX, "core.command.balance.get.success",
                            Component.text(target.getName(), NamedTextColor.YELLOW), money(gamer.getBalance())));
        }
    }
}
