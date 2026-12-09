package me.mykindos.betterpvp.core.client.gamer.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@CustomLog
@Singleton
public class BalanceCommand extends Command {

    private static final String ECONOMY_PREFIX = "core.prefix.economy";

    @Inject
    BalanceCommand(GiveBalanceSubCommand give, SetBalanceSubCommand set, GetBalanceSubCommand get) {
        aliases.addAll(List.of("bal", "money"));
        subCommands.add(give);
        subCommands.add(set);
        subCommands.add(get);
    }

    @Override
    public String getName() {
        return "balance";
    }

    @Override
    public String getDescription() {
        return "core.command.balance.description";
    }

    /**
     * Moves the player's balance to {@code target}. Their copy on this server may be behind what other servers
     * posted, so it is read again from the ledger before the difference is worked out.
     */
    static CompletableFuture<LedgerReceipt> setBalance(Ledger ledger, Gamer gamer, long target, String reason) {
        return ledger.open(gamer).thenCompose(opened -> opened.isPosted()
                ? adjust(ledger, gamer, target - gamer.getBalance(), reason)
                : CompletableFuture.completedFuture(opened));
    }

    /** Gives {@code gamer} {@code delta} coins, or takes them when it is negative. */
    private static CompletableFuture<LedgerReceipt> adjust(Ledger ledger, Gamer gamer, long delta, String reason) {
        if (delta == 0) {
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.POSTED));
        }
        final LedgerParty admin = LedgerParty.system(LedgerAccounts.ADMIN);
        return delta > 0
                ? ledger.move(admin, LedgerParty.of(gamer), delta, reason)
                : ledger.move(LedgerParty.of(gamer), admin, -delta, reason);
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        final Gamer gamer = client.getGamer();
        final int balance = (Integer) gamer.getProperty(GamerProperty.BALANCE).orElse(0);
        UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.view",
                Component.text("$" + String.format("%,d", balance), NamedTextColor.GREEN));
    }

    @Singleton
    static final class GiveBalanceSubCommand extends Command {

        private final ClientManager clientManager;
        private final Ledger ledger;

        @Inject
        GiveBalanceSubCommand(ClientManager clientManager, Ledger ledger) {
            this.clientManager = clientManager;
            this.ledger = ledger;
        }

        @Override
        public String getName() {
            return "give";
        }

        @Override
        public String getDescription() {
        return "core.command.give-balance.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            if (args.length != 2) {
                UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.give.usage");
                return;
            }

            clientManager.search(player).offline(args[0]).thenAcceptAsync(targetClientOptional -> {
                if (targetClientOptional.isEmpty()) {
                    UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.player_not_found",
                            Component.text(args[0], NamedTextColor.YELLOW));
                    return;
                }
                final Client targetClient = targetClientOptional.get();

                try {
                    int amountToPay = Integer.parseInt(args[1]);

                    final Gamer targetGamer = targetClient.getGamer();
                    // Opened first, so the coins land on top of a balance from before the ledger
                    ledger.open(targetGamer).thenCompose(opened -> opened.isPosted()
                            ? adjust(ledger, targetGamer, amountToPay, "admin.give")
                            : CompletableFuture.completedFuture(opened)).thenAccept(receipt -> {
                        if (!receipt.isPosted()) {
                            UtilMessage.message(player, ECONOMY_PREFIX, "core.ledger.unavailable");
                            return;
                        }
                        UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.give.success",
                                Component.text(targetClient.getName(), NamedTextColor.YELLOW),
                                Component.text("$" + String.format("%,d", amountToPay), NamedTextColor.GREEN));

                        Player targetPlayer = Bukkit.getPlayer(UUID.fromString(targetGamer.getUuid()));
                        if (targetPlayer != null) {
                            UtilMessage.message(targetPlayer, ECONOMY_PREFIX, "core.command.balance.pay.received",
                                    Component.text("$" + String.format("%,d", amountToPay), NamedTextColor.GREEN),
                                    Component.text(player.getName(), NamedTextColor.YELLOW));
                        }

                        log.info("{} gave {} ${}", player, targetClient.getName(), amountToPay).submit();
                    });

                } catch (NumberFormatException ex) {
                    UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.invalid_number");
                }
            });
        }

        @Override
        public String getArgumentType(int arg) {
            return arg == 1 ? ArgumentType.PLAYER.name() : ArgumentType.NONE.name();
        }

        @Override
        public Rank getRequiredRank() {
            return Rank.ADMIN;
        }
    }

    @Singleton
    static final class SetBalanceSubCommand extends Command {

        private final ClientManager clientManager;
        private final Ledger ledger;

        @Inject
        SetBalanceSubCommand(ClientManager clientManager, Ledger ledger) {
            this.clientManager = clientManager;
            this.ledger = ledger;
        }

        @Override
        public String getName() {
            return "set";
        }

        @Override
        public String getDescription() {
        return "core.command.set-balance.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            if (args.length != 2) {
                UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.set.usage");
                return;
            }

            clientManager.search(player).offline(args[0]).thenAcceptAsync(targetClientOptional -> {
                if (targetClientOptional.isEmpty()) {
                    UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.player_not_found",
                            Component.text(args[0], NamedTextColor.YELLOW));
                    return;
                }
                final Client targetClient = targetClientOptional.get();

                try {
                    int amount = Integer.parseInt(args[1]);

                    final Gamer targetGamer = targetClient.getGamer();
                    setBalance(ledger, targetGamer, amount, "admin.set").thenAccept(receipt -> {
                        if (!receipt.isPosted()) {
                            UtilMessage.message(player, ECONOMY_PREFIX, "core.ledger.unavailable");
                            return;
                        }
                        UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.set.success",
                                Component.text(targetClient.getName(), NamedTextColor.YELLOW),
                                Component.text("$" + String.format("%,d", amount), NamedTextColor.GREEN));

                        log.info("{} set {}'s balance to ${}", player, targetClient.getName(), amount).submit();
                    });

                } catch (NumberFormatException ex) {
                    UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.invalid_number");
                }
            });
        }

        @Override
        public String getArgumentType(int arg) {
            return arg == 1 ? ArgumentType.PLAYER.name() : ArgumentType.NONE.name();
        }

        @Override
        public Rank getRequiredRank() {
            return Rank.ADMIN;
        }
    }

    @Singleton
    static final class GetBalanceSubCommand extends Command {

        private final ClientManager clientManager;

        @Inject
        GetBalanceSubCommand(ClientManager clientManager) {
            this.clientManager = clientManager;
        }

        @Override
        public String getName() {
            return "get";
        }

        @Override
        public String getDescription() {
        return "core.command.get-balance.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            if (args.length < 1) {
                UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.get.usage");
                return;
            }

            clientManager.search(player).offline(args[0]).thenAcceptAsync(targetClientOptional -> {
                if (targetClientOptional.isEmpty()) {
                    UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.player_not_found",
                            Component.text(args[0], NamedTextColor.YELLOW));
                    return;
                }
                final Client targetClient = targetClientOptional.get();

                final Gamer targetGamer = targetClient.getGamer();

                UtilMessage.message(player, ECONOMY_PREFIX, "core.command.balance.get.success",
                        Component.text(targetClient.getName(), NamedTextColor.YELLOW),
                        Component.text("$" + String.format("%,d", targetGamer.getBalance()), NamedTextColor.GREEN));
            });
        }

        @Override
        public String getArgumentType(int arg) {
            return arg == 1 ? ArgumentType.PLAYER.name() : ArgumentType.NONE.name();
        }

        @Override
        public Rank getRequiredRank() {
            return Rank.ADMIN;
        }
    }

}
