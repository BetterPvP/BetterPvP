package me.mykindos.betterpvp.core.command.commands.general;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.CommandsConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundTakes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import org.bukkit.entity.Player;

@Singleton
public class DailyCommand extends Command {

    public static String DAILY = "Daily";

    private final CooldownManager cooldownManager;
    private final TypedConfig<CommandsConfig> commandsConfig;
    private final Ledger ledger;

    @Inject
    DailyCommand(CooldownManager cooldownManager, Ledger ledger, TypedConfig<CommandsConfig> commandsConfig) {
        this.cooldownManager = cooldownManager;
        this.ledger = ledger;
        this.commandsConfig = commandsConfig;
    }

    @Override
    public String getName() {
        return "daily";
    }

    @Override
    public String getDescription() {
        return "core.command.daily.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (!ledger.isAvailable()) {
            UtilMessage.message(player, COMMAND_PREFIX, "core.ledger.unavailable");
            return;
        }
        if(cooldownManager.use(player, DAILY, 86400000, false, false)) {
            Gamer gamer = client.getGamer();
            final int coins = commandsConfig.get().getDailyCoins();

            ledger.move(LedgerParty.system(LedgerAccounts.DAILY), LedgerParty.of(gamer), coins, "daily").thenAccept(receipt -> {
                if (receipt.isPosted()) {
                    SoundTakes.COINS.play(player);
                    UtilMessage.message(player, COMMAND_PREFIX, "core.command.daily.claimed",
                            Component.text(UtilFormat.formatNumber(coins)).color(NamedTextColor.GREEN));
                } else {
                    UtilMessage.message(player, COMMAND_PREFIX, "core.ledger.unavailable");
                }
            });

        } else {
            UtilMessage.message(player, COMMAND_PREFIX, "core.command.daily.already");
        }
    }
}
