package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import me.mykindos.betterpvp.core.locale.Translations;


@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierSetEnergyCommand extends ClanBrigadierCommand {

    private final CommandArgument<Clan> clan = CommandArgument.of("Clan", BPvPClansArgumentTypes::clan);
    private final CommandArgument<Integer> energy = CommandArgument.of("energy", () -> IntegerArgumentType.integer(1));

    @Inject
    protected BrigadierSetEnergyCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "setenergy", "clans.command.set-energy.description");
        anySender(this::run, clan, energy);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        final Clan target = input.get(clan);
        final int energy = input.get(this.energy);

        int oldEnergy = target.getEnergy();
        target.setEnergy(energy);

        UtilMessage.message(sender, "clans.prefix", "clans.command.clan.set-energy.success",
                Component.text(target.getEnergy(), NamedTextColor.YELLOW),
                Component.text(target.getEnergyTimeRemaining(), NamedTextColor.GOLD),
                Component.text(oldEnergy, NamedTextColor.YELLOW));
        clientManager.sendMessageToRank("clans.prefix", Translations.component("clans.command.clan.set-energy.mod-notification",
                Component.text(sender.getName(), NamedTextColor.YELLOW),
                Component.text(target.getName(), NamedTextColor.YELLOW),
                Component.text(target.getEnergy(), NamedTextColor.GREEN),
                Component.text(target.getEnergyTimeRemaining(), NamedTextColor.YELLOW)), Rank.HELPER);
    }
}
