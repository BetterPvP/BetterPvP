package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.MemberDemoteEvent;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierDemoteSubCommand extends BrigadierClanSubCommand {

    private final CommandArgument<ClanMember> demotable = CommandArgument
            .of("Demotable Clan Member", BPvPClansArgumentTypes::demotableClanMember)
            .requires(sourceStack -> this.executorHasAClan(sourceStack) && !senderIsAdministrating(sourceStack));
    // Administrating clients can demote anyone
    private final CommandArgument<ClanMember> anyMember = CommandArgument
            .of("Admin Demotable Clan Member", BPvPClansArgumentTypes::clanMember)
            .requires(sourceStack -> this.executorHasAClan(sourceStack) && senderIsAdministrating(sourceStack));

    @Inject
    protected BrigadierDemoteSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "demote", "clans.command.demote.description");
        clanOnly(this::demote, demotable);
        clanOnly(this::demoteAsAdmin, anyMember);
    }

    private void demote(ClanInput input) throws CommandSyntaxException {
        final ClanMember target = input.get(demotable);

        final Player player = input.player();
        final Clan origin = input.clan();

        doDemote(player, origin, target);
    }

    private void demoteAsAdmin(ClanInput input) throws CommandSyntaxException {
        final ClanMember target = input.get(anyMember);

        final Player player = input.player();
        final Clan origin = input.clan();

        doDemote(player, origin, target);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }

    /**
     *
     * @param demoter the player demoting
     * @param clan the clan that this demotion is happening in
     * @param toDemote the member to demote
     */
    private void doDemote(@NotNull final Player demoter, @NotNull final Clan clan, @NotNull final ClanMember toDemote) throws CommandSyntaxException {
        if (toDemote.getRank() == ClanMember.MemberRank.RECRUIT) {
            throw ClanArgumentException.TARGET_MEMBER_RANK_TOO_LOW.create(toDemote.getClientName());
        }
        UtilServer.callEvent(new MemberDemoteEvent(demoter, clan, toDemote));
        SoundEffect.LOW_PITCH_PLING.play(demoter);
    }
}
