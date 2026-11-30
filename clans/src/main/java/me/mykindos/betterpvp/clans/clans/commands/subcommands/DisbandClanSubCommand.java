package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.SubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.impl.ConfirmationMenu;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.slf4j.MDC;

import java.util.Optional;

@CustomLog
@Singleton
@SubCommand(ClanCommand.class)
public class DisbandClanSubCommand extends ClanSubCommand {

    @Inject
    DisbandClanSubCommand(ClanManager clanManager, ClientManager clientManager) {
        super(clanManager, clientManager);
    }

    @Override
    public String getName() {
        return "disband";
    }

    @Override
    public String getDescription() {
        return "clans.command.disband-clan.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

        Clan clan = clanManager.getClanByPlayer(player).orElseThrow();
        Optional<ClanMember> leaderOptional = clan.getLeader();
        if (leaderOptional.isPresent()) {
            ClanMember leader = leaderOptional.get();

            if (!leader.getUuid().equals(client.getUniqueId()) && !client.isAdministrating()) {
                UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.disband.no-permission");
                return;
            }

            if(clanManager.getPillageHandler().isBeingPillaged(clan)){
                UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.disband.pillaged");
                return;
            }

            new ConfirmationMenu(Translations.component("clans.command.clan.disband.confirmation").toString(), success -> {
                if (success) {
                    Bukkit.getPluginManager().callEvent(new ClanDisbandEvent(player, clan));
                }
            }).show(player);

        } else {
            MDC.put("clanId", clan.getId() + "");
            MDC.put("clanName", clan.getName());
            log.warn("Clan does not have a leader?").submit();
            MDC.clear();
        }


    }

    @Override
    public ClanMember.MemberRank getRequiredMemberRank() {
        return ClanMember.MemberRank.LEADER;
    }
}
