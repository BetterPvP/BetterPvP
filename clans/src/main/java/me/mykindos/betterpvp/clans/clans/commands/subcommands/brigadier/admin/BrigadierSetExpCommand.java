package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.DoubleArgumentType;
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
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;


@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierSetExpCommand extends ClanBrigadierCommand {

    private final CommandArgument<Clan> clan = CommandArgument.of("Clan", BPvPClansArgumentTypes::clan);
    private final CommandArgument<Double> experience = CommandArgument.of("experience", () -> DoubleArgumentType.doubleArg(0));

    @Inject
    protected BrigadierSetExpCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "setexp", "clans.command.set-exp.description");
        anySender(this::run, clan, experience);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        final Clan target = input.get(clan);
        final double experience = input.get(this.experience);

        double prevExperience = target.getExperience();
        long prevLevel = target.getLevel();
        target.setExperience(experience);
        double newExperience = target.getExperience();
        long newLevel = target.getLevel();

        final Component targetName = Component.text(target.getName(), NamedTextColor.YELLOW);
        final Component from = Component.text(String.format("%,.1f", prevExperience), NamedTextColor.GREEN);
        final Component fromLevel = Component.text(String.format("%,d", prevLevel), NamedTextColor.GREEN);
        final Component to = Component.text(String.format("%,.1f", newExperience), NamedTextColor.GREEN);
        final Component toLevel = Component.text(String.format("%,d", newLevel), NamedTextColor.GREEN);
        UtilMessage.message(sender, "clans.prefix", "clans.command.clan.set-exp.success", targetName, from, fromLevel, to, toLevel);
        clientManager.sendMessageToRank("clans.prefix", Translations.component("clans.command.clan.set-exp.mod-notification",
                Component.text(sender.getName(), NamedTextColor.YELLOW), targetName, from, fromLevel, to, toLevel), Rank.HELPER);
    }
}
