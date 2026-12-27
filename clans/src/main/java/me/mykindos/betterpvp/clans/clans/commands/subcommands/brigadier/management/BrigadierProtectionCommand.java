package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.menu.impl.ConfirmationMenu;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

/**
 * Ends the executor's clan's new-clan protection early, after a confirmation.
 */
@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierProtectionCommand extends BrigadierClanSubCommand {

    @Inject
    protected BrigadierProtectionCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "protection", "clans.command.protection.description");
        clanOnly(this::run);
    }

    private void run(ClanInput input) {
        final Player executor = input.player();
        final Clan clan = input.clan();
        if (!clan.isNoDominanceCooldownActive()) {
            UtilMessage.message(executor, "clans.prefix", "clans.command.clan.protection.not-active");
            return;
        }
        new ConfirmationMenu(menuTitle(executor, "clans.command.clan.protection.confirmation"), success -> {
            if (Boolean.TRUE.equals(success)) {
                clan.saveProperty(ClanProperty.NO_DOMINANCE_COOLDOWN, 0L);
                UtilMessage.message(executor, "clans.prefix", "clans.command.clan.protection.success");
            }
        }).show(executor);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }
}
