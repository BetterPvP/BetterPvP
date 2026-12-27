package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.List;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.menus.BannerMenu;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierBannerCommand extends BrigadierClanSubCommand {
    @Inject
    protected BrigadierBannerCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "setbanner", "clans.command.banner.description");
        this.getAliases().addAll(List.of("banner", "setclanbanner"));
        clanOnly(this::run);
    }

    private void run(ClanInput input) {
        final Player executor = input.player();
        final Clan executorClan = input.clan();

        new BannerMenu(executorClan, null).show(executor);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }
}
