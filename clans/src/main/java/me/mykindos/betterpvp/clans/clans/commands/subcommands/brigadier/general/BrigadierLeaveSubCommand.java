package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Optional;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.MemberLeaveClanEvent;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.menu.impl.ConfirmationMenu;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import me.mykindos.betterpvp.core.locale.Translations;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierLeaveSubCommand extends BrigadierClanSubCommand {

    @Inject
    protected BrigadierLeaveSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "leave", "clans.command.leave.description");
        clanOnly(this::run);
    }

    private void run(ClanInput input) throws CommandSyntaxException {
        final Player executor = input.player();
        final Clan executorClan = input.clan();

        final Optional<ClanMember> leaderOptional = executorClan.getLeader();
        //skip leader check if sender is administrating or there is no leader
        if (!senderIsAdministrating(input.context().getSource())
                && leaderOptional.isPresent()) {
            final ClanMember leader = leaderOptional.get();
            if (leader.equals(executorClan.getMember(executor.getUniqueId()))) {
                throw ClanArgumentException.LEADER_CANNOT_LEAVE.create();
            }
        }

        final Optional<Clan> locationClanOptional = this.clanManager.getClanByLocation(executor.getLocation());
        if (locationClanOptional.isPresent()) {
            final Clan locationClan = locationClanOptional.get();
            if (executorClan.isEnemy(locationClan)) {
                throw ClanArgumentException.CANNOT_LEAVE_IN_ENEMY_TERRITORY.create();
            }
        }

        new ConfirmationMenu(menuTitle(executor, "clans.command.clan.leave.confirmation"), success -> {
            if (success) {
                UtilServer.callEvent(new MemberLeaveClanEvent(executor, executorClan));
            }
        }).show(executor);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.RECRUIT;
    }

    @Override
    public boolean requirement(CommandSourceStack source) {
        boolean passesPrevious = super.requirement(source);
        if (!passesPrevious) return false;

        //allow administrating clients to run command
        if (senderIsAdministrating(source)) return true;

        if (!(source.getSender() instanceof final Player player)) return false;

        //prevent normal clan leaders from leaving their clans
        final Optional<Clan> clanOptional = clanManager.getClanByPlayer(player);
        if (clanOptional.isEmpty()) return false;
        final Clan clan = clanOptional.get();

        return !clan.getMember(player.getUniqueId()).hasRank(ClanMember.MemberRank.LEADER);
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
            final ClanMember.MemberRank rank = clan.getMember(executor.getUniqueId()).getRank();
            if (!rank.hasRank(ClanMember.MemberRank.LEADER)) {
                hasClanRank = rank.hasRank(this.requiredMemberRank());
            }
        }
        component = component.appendNewline();
        component = component.append(clanRequirementLine(true, inClan));
        component = component.appendNewline();
        component = component.append(clanRankRequirementLine(requiredMemberRank(), hasClanRank));
        component = component.appendNewline();
        component = component.append(Translations.component("clans.command.requirement.leader-cannot-use",
                Component.text(ClanMember.MemberRank.LEADER.name(), NamedTextColor.LIGHT_PURPLE)).color(NamedTextColor.WHITE));
        return component;
    }
}
