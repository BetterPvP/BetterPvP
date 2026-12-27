package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;


@Singleton
@CustomLog
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierRenameCommand extends ClanBrigadierCommand {

    private final CommandArgument<String> clanName = CommandArgument.of("Clan Name", BPvPClansArgumentTypes::clanName)
            .requires((source) -> this.executorHasAClan(source) && !this.senderIsAdministrating(source));
    // Administrating senders use this one, which skips the filter and name checks
    private final CommandArgument<String> anyName = CommandArgument.of("Admin Clan Name", StringArgumentType::string)
            .requires(source -> this.executorHasAClan(source) && this.senderIsAdministrating(source));

    private final IFilterService filterService;
    @Inject
    protected BrigadierRenameCommand(ClientManager clientManager, ClanManager clanManager, IFilterService filterService) {
        super(clientManager, clanManager, "rename", "clans.command.rename.description");
        this.filterService = filterService;
        clanOnly(this::rename, clanName);
        clanOnly(this::renameAsAdmin, anyName);
    }

    private void rename(ClanInput input) {
        final String name = input.get(clanName);
        final Player executor = input.player();
        final Clan executorClan = input.clan();
        filterService.isFiltered(name).thenAccept((filtered) -> {
            if (filtered) {
                UtilMessage.sendCommandSyntaxException(input.sender(), ClanArgumentException.NAME_IS_FILTERED.create(name));
                return;
            }
            // The filter answers on its own thread, so the rename goes back to the main thread
            UtilServer.runTask(JavaPlugin.getPlugin(Clans.class), () -> renameClan(executor, executorClan, name));
        });
    }

    private void renameAsAdmin(ClanInput input) throws CommandSyntaxException {
        final String name = input.get(anyName);
        final Player executor = input.player();
        final Clan executorClan = input.clan();
        if (clanManager.getClanByName(name).isPresent()) {
            throw ClanArgumentException.NAME_ALREADY_EXISTS.create(name);
        }
        renameClan(executor, executorClan, name);
    }

    private void renameClan(final Player player, final Clan clan, final String name){
        final String oldName = clan.getName();
        clan.setName(name);
        clientManager.sendMessageToRank("clans.prefix", Translations.component("clans.command.clan.rename.notification",
                Component.text(player.getName(), NamedTextColor.YELLOW), Component.text(oldName, NamedTextColor.YELLOW),
                Component.text(name, NamedTextColor.YELLOW)), Rank.ADMIN);
        clanManager.updateClanName(clan);

        log.info("{} has renamed a clan from {} to {}!", player.getName(), oldName, name)
                .setAction("CLAN_RENAME").addClientContext(player, false).addClanContext(clan).submit();
    }
}
