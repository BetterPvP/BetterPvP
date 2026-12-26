package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Optional;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public abstract class BrigadierClanSubCommand extends ClanBrigadierCommand {
    @Inject
    protected BrigadierClanSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager);
    }

    protected BrigadierClanSubCommand(ClientManager clientManager, ClanManager clanManager, String name, String descriptionKey) {
        super(clientManager, clanManager, name, descriptionKey);
    }

    @Override
    public boolean requirement(CommandSourceStack source) {
        return super.requirement(source) && senderHasClanRank(source);
    }

    @Override
    public Component getRequirementComponent(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final Player executor = getPlayerFromExecutor(context);
        Component component = super.getRequirementComponent(context);
        final Optional<Clan> clanOptional = clanManager.getClanByPlayer(executor.getUniqueId());
        final boolean inClan = clanOptional.isPresent();
        boolean hasClanRank = false;
        if (clanOptional.isPresent()) {
            final Clan clan = clanOptional.get();
            hasClanRank = clan.getMember(executor.getUniqueId()).hasRank(this.requiredMemberRank());
        }
        component = component.appendNewline();
        component = component.append(clanRequirementLine(true, inClan));
        component = component.appendNewline();
        component = component.append(clanRankRequirementLine(requiredMemberRank(), hasClanRank));
        return component;
    }

    protected abstract ClanMember.MemberRank requiredMemberRank();

    protected boolean senderHasClanRank(CommandSourceStack stack) {
        final CommandSender sender = stack.getSender();
        if (!(sender instanceof final Player player)) return true;

        final Client client = clientManager.search().online(player);
        if (client.isAdministrating()) return true;

        // Staff running this as someone else through /execute skip the clan rank. Running it as themselves, they don't.
        final boolean asSelf = stack.getExecutor() == null || player.equals(stack.getExecutor());
        if (!asSelf && (sender.isOp() || client.hasRank(Rank.ADMIN))) return true;

        final Optional<Clan> clanOptional = clanManager.getClanByPlayer(player);
        if (clanOptional.isEmpty()) return false;
        final Clan clan = clanOptional.get();
        return clan.getMember(player.getUniqueId()).hasRank(requiredMemberRank());
    }
}
