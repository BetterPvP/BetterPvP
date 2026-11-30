package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.MemberLeaveClanEvent;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.SubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.impl.ConfirmationMenu;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

import java.util.Optional;

@Singleton
@SubCommand(ClanCommand.class)
public class LeaveSubCommand extends ClanSubCommand {

    @Inject
    LeaveSubCommand(final ClanManager clanManager, final ClientManager clientManager) {
        super(clanManager, clientManager);
    }

    @Override
    public String getName() {
        return "leave";
    }

    @Override
    public String getDescription() {
        return "clans.command.leave.description";
    }

    @Override
    public void execute(final Player player, final Client client, final String... args) {

        final Clan clan = this.clanManager.getClanByPlayer(player).orElseThrow();

        final Optional<Clan> locationClanOptional = this.clanManager.getClanByLocation(player.getLocation());
        if (locationClanOptional.isPresent()) {
            final Clan locationClan = locationClanOptional.get();
            if (clan.isEnemy(locationClan)) {
                UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.leave.enemy-territory");
                return;
            }
        }

        final Optional<ClanMember> leaderOptional = clan.getLeader();
        if (leaderOptional.isPresent()) {
            final ClanMember leader = leaderOptional.get();
            if (leader.getUuid().equals(player.getUniqueId())) {
                if (clan.getMembers().size() > 1) {
                    UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.leave.leadership");
                    return;
                } else if (clan.getMembers().size() == 1) {
                    player.chat("/clan disband");
                    return;
                }
            }
        }

        new ConfirmationMenu(Translations.component("clans.command.clan.leave.confirmation").toString(), success -> {
            if (success) {
                UtilServer.callEvent(new MemberLeaveClanEvent(player, clan));
            }
        }).show(player);
    }
}
