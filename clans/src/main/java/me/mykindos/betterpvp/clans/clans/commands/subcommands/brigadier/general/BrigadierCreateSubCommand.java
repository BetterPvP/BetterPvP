package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanCreateEvent;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierCreateSubCommand extends ClanBrigadierCommand {

    private final CommandArgument<String> clanName = CommandArgument.of("Clan Name", BPvPClansArgumentTypes::clanName)
            .requires((source) -> !this.executorHasAClan(source) && !this.senderIsAdministrating(source));
    // Administrating senders use this one, which skips the filter and name checks
    private final CommandArgument<String> anyName = CommandArgument.of("Admin Clan Name", StringArgumentType::string)
            .requires(source -> !this.executorHasAClan(source) && this.senderIsAdministrating(source));

    private final IFilterService filterService;
    @Inject
    protected BrigadierCreateSubCommand(ClientManager clientManager, ClanManager clanManager, IFilterService filterService) {
        super(clientManager, clanManager, "create", "clans.command.create-clan.description");
        this.filterService = filterService;
        playerOnly(this::create, clanName);
        playerOnly(this::createAsAdmin, anyName);
    }

    private void create(PlayerInput input) {
        final String name = input.get(clanName);
        final Player player = input.player();
        filterService.isFiltered(name)
                .thenAccept((filtered) -> {
                    if (filtered) {
                        UtilMessage.sendCommandSyntaxException(input.sender(), ClanArgumentException.NAME_IS_FILTERED.create(name));
                        return;
                    }
                    createClan(player, name);
                });
    }

    private void createAsAdmin(PlayerInput input) throws CommandSyntaxException {
        final String name = input.get(anyName);
        final Player player = input.player();
        if (clanManager.getClanByName(name).isPresent()) {
            throw ClanArgumentException.NAME_ALREADY_EXISTS.create(name);
        }
        createClan(player, name);
    }

    @Override
    public boolean requirement(CommandSourceStack source) {
        return super.requirement(source) && !executorHasAClan(source);
    }

    @Override
    public Component getRequirementComponent(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Component component = super.getRequirementComponent(context);
        boolean inClan = executorHasAClan(context.getSource());
        component = component.appendNewline();
        component = component.append(clanRequirementLine(false, inClan));
        return component;
    }

    private void createClan(Player creator, String name) {
        UtilServer.runTask(JavaPlugin.getPlugin(Clans.class), () -> {
            Clan clan = new Clan(SnowflakeIdGenerator.ID_GENERATOR.nextId());
            clan.setName(name);
            clan.setOnline(true);
            clan.getProperties().registerListener(clan);
            ClanCreateEvent event = new ClanCreateEvent(creator, clan);
            UtilServer.callEvent(event);
        });
    }
}
