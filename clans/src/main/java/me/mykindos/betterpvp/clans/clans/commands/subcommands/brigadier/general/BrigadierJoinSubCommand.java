package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.events.MemberJoinClanEvent;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.arguments.types.clan.ClanArgument;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierNodes;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierJoinSubCommand extends ClanBrigadierCommand {

    @Inject
    protected BrigadierJoinSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager);
    }

    /**
     * Used in retrieving path for config options
     *
     * @return the name of this command
     */
    @Override
    public String getName() {
        return "join";
    }

    /**
     * Gets the description of this command, used in registration
     *
     * @return the description
     */
    @Override
    public String getDescription() {
        return "Joins the specified clan";
    }

    @Override
    public Component getDescriptionComponent() {
        return Translations.component("clans.command.join.description");
    }

    /**
     * Define the command, using normal rank based permissions
     * Requires sender to have required rank and executor to be a player
     *
     * @return the builder to be used in Build
     */
    @Override
    public LiteralArgumentBuilder<CommandSourceStack> define() {
        return BrigadierNodes.literal(getName())
                .then(BrigadierNodes.argument("Clan", BPvPClansArgumentTypes.clan(), this::senderIsAdministrating)
                                .executes(context -> {
                                    final Clan target = context.getArgument("Clan", Clan.class);
                                    final Player player = getPlayerFromExecutor(context);
                                    if (clanManager.getClanByPlayer(player).isPresent()) throw ClanArgumentException.MUST_NOT_BE_IN_A_CLAN_EXCEPTION.create(player.getName());

                                    final Component notification = Translations.component("clans.command.clan.join.forced-mod-notification",
                                            Component.text(context.getSource().getSender().getName(), NamedTextColor.YELLOW),
                                            Component.text(player.getName(), NamedTextColor.YELLOW),
                                            Component.text(target.getName(), NamedTextColor.AQUA));
                                    clientManager.sendMessageToRank("clans.prefix", notification, Rank.HELPER);

                                    doJoin(player, target);
                                    return Command.SINGLE_SUCCESS;
                                })
                )
                .then(BrigadierNodes.argument("Joinable Clan", joinableClan(),
                                        (source) -> !this.executorHasAClan(source) && !this.senderIsAdministrating(source))
                                .executes(context -> {
                                    final Clan target = context.getArgument("Joinable Clan", Clan.class);

                                    final Player player = getPlayerFromExecutor(context);

                                    final Client client = getClientFromExecutor(context);

                                    clanManager.canJoinClan(client, target);
                                    clanManager.canJoinFromThrow(player.getLocation(), target);

                                    doJoin(player, target);
                                    return Command.SINGLE_SUCCESS;
                                })
                );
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

    private ClanArgument joinableClan() {
        return new ClanArgument("Joinable Clan", clanManager,
                (executor, target) -> clanManager.canJoinClan(clientManager.search().online(executor), target));
    }

    /**
     *
     * @param joiner the player joining
     * @param clan the clan that this join is happening in
     */
    private void doJoin(Player joiner, Clan clan) {
        UtilServer.callEvent(new MemberJoinClanEvent(joiner, clan));
    }
}
