package me.mykindos.betterpvp.clans.commands.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.core.vault.restriction.ClanVaultRestrictions;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public class ClansCommand extends Command implements IConsoleCommand {

    @Inject
    ClansCommand(ReloadCommand reload) {
        subCommands.add(reload);
    }

    @Override
    public String getName() {
        return "clans";
    }

    @Override
    public String getDescription() {
        return "clans.command.clans.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

    }

    @Override
    public void execute(CommandSender sender, String[] args) {

    }

    @Override
    public Rank getRequiredRank() {
        return Rank.ADMIN;
    }

    @Singleton
    static class ReloadCommand extends Command implements IConsoleCommand {

        private final Clans clans;
        private final TipManager tipManager;
        private final ClanVaultRestrictions clanVaultRestrictions;

        @Inject
        ReloadCommand(Clans clans, TipManager tipManager, ClanVaultRestrictions clanVaultRestrictions) {
            this.clans = clans;
            this.tipManager = tipManager;
            this.clanVaultRestrictions = clanVaultRestrictions;
        }

        @Override
        public String getName() {
            return "reload";
        }

        @Override
        public String getDescription() {
        return "clans.command.reload.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            execute(player, args);
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            clans.reload();
            clans.getReloadables().forEach(Reloadable::reload);

            clans.getCommandLoader().reload(clans.getClass().getPackageName());
            tipManager.reloadTips(clans);

            clanVaultRestrictions.reload();


            UtilMessage.message(sender, "clans.prefix", "clans.command.clans.reload.success");
        }
    }
}
