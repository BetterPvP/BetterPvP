package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Optional;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanKickMemberEvent;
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

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierKickSubCommand extends BrigadierClanSubCommand {

    private final CommandArgument<ClanMember> kickable = CommandArgument
            .of("Kickable Clan Member", BPvPClansArgumentTypes::lowerRankClanMember)
            .requires(source -> executorHasAClan(source) && !senderIsAdministrating(source));
    // Administrating clients can kick any member
    private final CommandArgument<ClanMember> anyMember = CommandArgument
            .of("Admin Kickable Clan Member", BPvPClansArgumentTypes::clanMember)
            .requires(source -> executorHasAClan(source) && senderIsAdministrating(source));

    @Inject
    protected BrigadierKickSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "kick", "clans.command.kick.description");
        clanOnly(this::kick, kickable);
        clanOnly(input -> doKick(input.player(), input.clan(), input.get(anyMember)), anyMember);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }

    private void kick(ClanInput input) throws CommandSyntaxException {
        final ClanMember target = input.get(kickable);
        final Player targetPlayer = target.getPlayer();
        if (targetPlayer != null) {
            final Optional<Clan> locationClan = clanManager.getClanByLocation(targetPlayer.getLocation());
            if (locationClan.isPresent() && input.clan().isEnemy(locationClan.get())) {
                throw ClanArgumentException.TARGET_MEMBER_IN_ENEMY_TERRITORY.create(target.getClientName());
            }
        }
        doKick(input.player(), input.clan(), target);
    }

    /**
     *
     * @param kicker the player kicking
     * @param clan the clan that this kick is happening in
     * @param toKick the member to kick
     */
    private void doKick(Player kicker, Clan clan, ClanMember toKick) {
        UtilServer.callEvent(new ClanKickMemberEvent(kicker, clan, toKick));
        SoundEffect.LOW_PITCH_PLING.play(kicker);
    }
}
