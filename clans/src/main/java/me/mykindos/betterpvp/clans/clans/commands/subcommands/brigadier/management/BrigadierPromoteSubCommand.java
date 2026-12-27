package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.MemberDemoteEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberPromoteEvent;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.menu.impl.ConfirmationMenu;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.Component;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierPromoteSubCommand extends BrigadierClanSubCommand {

    private final CommandArgument<ClanMember> promotable = CommandArgument
            .of("Promotable Clan Member", BPvPClansArgumentTypes::promotableClanMember)
            .requires(sourceStack -> this.executorHasAClan(sourceStack) && !senderIsAdministrating(sourceStack));
    // Administrating clients can promote anyone
    private final CommandArgument<ClanMember> anyMember = CommandArgument
            .of("Admin Promotable Clan Member", BPvPClansArgumentTypes::clanMember)
            .requires(sourceStack -> this.executorHasAClan(sourceStack) && senderIsAdministrating(sourceStack));

    @Inject
    protected BrigadierPromoteSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "promote", "clans.command.promote.description");
        clanOnly(this::promote, promotable);
        clanOnly(this::promoteAsAdmin, anyMember);
    }

    private void promote(ClanInput input) {
        final ClanMember target = input.get(promotable);

        final Player player = input.player();
        final Clan origin = input.clan();
        final ClanMember executor = origin.getMember(player.getUniqueId());

        if (executor.getRank() == ClanMember.MemberRank.LEADER && target.getRank() == ClanMember.MemberRank.ADMIN) {
            new ConfirmationMenu(menuTitle(player, "clans.command.clan.promote.leader-confirmation", Component.text(target.getClientName())), success -> {
                if (success) {
                    UtilServer.callEvent(new MemberDemoteEvent(player, origin, executor));
                    UtilServer.callEvent(new MemberPromoteEvent(player, origin, target));
                }
            }).show(player);
            return;
        }

        doPromote(player, origin, target);
    }

    private void promoteAsAdmin(ClanInput input) {
        final ClanMember target = input.get(anyMember);

        final Player player = input.player();
        final Clan origin = input.clan();

        doPromote(player, origin, target);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }

    /**
     *
     * @param promoter the player promoting
     * @param clan the clan that this promotion is happening in
     * @param toPromote the member to promote
     */
    private void doPromote(Player promoter, Clan clan, ClanMember toPromote) {
        UtilServer.callEvent(new MemberPromoteEvent(promoter, clan, toPromote));
        SoundEffect.HIGH_PITCH_PLING.play(promoter);
    }
}
