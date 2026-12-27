package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.leveling.ClanPerkManager;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Shows the Y levels the executor's clan can farm at, and whether its crops grow while it is offline.
 */
@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierFarmingInfoCommand extends BrigadierClanSubCommand {

    private final int baseFarmingY;
    private final int baseFarmingLevels;
    private final boolean offlineGrowing;

    @Inject
    protected BrigadierFarmingInfoCommand(ClientManager clientManager, ClanManager clanManager, Clans clans) {
        super(clientManager, clanManager, "farminginfo", "clans.command.farming-info.description");
        getAliases().add("farminglevels");
        baseFarmingY = clans.getConfig().getInt("clans.farming.baseY", 0);
        baseFarmingLevels = clans.getConfig().getInt("clans.farming.baseFarmingLevels", 0);
        offlineGrowing = clans.getConfig().getBoolean("clans.farming.allowOfflineGrowing", false);
        clanOnly(this::run);
    }

    private void run(ClanInput input) {
        final Player executor = input.player();
        final Clan clan = input.clan();
        final int minY = ClanPerkManager.getInstance().computeFarmingLevelMinY(clan, baseFarmingY, baseFarmingLevels);
        UtilMessage.message(executor, "clans.prefix", farmingInfo(minY));
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.RECRUIT;
    }

    Component farmingInfo(int minY) {
        final Component onlineRequired = offlineGrowing
                ? Translations.component("clans.command.clan.farming.no").color(NamedTextColor.RED)
                : Translations.component("clans.command.clan.farming.yes").color(NamedTextColor.GREEN);
        return Translations.component("clans.command.clan.farming.header")
                .appendNewline()
                .append(Translations.component("clans.command.clan.farming.y-levels"))
                .append(Translations.component("clans.command.clan.farming.y-range",
                        Component.text(baseFarmingY), Component.text(minY)).color(NamedTextColor.GREEN))
                .appendNewline()
                .append(Translations.component("clans.command.clan.farming.online-growing-required"))
                .append(onlineRequired);
    }
}
