package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanEnemyEvent;
import me.mykindos.betterpvp.clans.commands.arguments.types.clan.ClanArgument;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierEnemyCommand extends BrigadierClanSubCommand {

    private final CommandArgument<Clan> enemyableClan = CommandArgument
            .of("Enemyable Clan", () -> ClanArgument.ofRelation("Enemyable Clan", clanManager, clanManager::canEnemyThrow))
            .requires(this::executorHasAClan);

    @Inject
    protected BrigadierEnemyCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "enemy", "clans.command.enemy.description");
        clanOnly(this::run, enemyableClan);
    }

    private void run(ClanInput input) throws CommandSyntaxException {
        final Clan target = input.get(enemyableClan);
        final Player player = input.player();
        final Clan origin = input.clan();

        doEnemy(player, origin, target);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }

    private void doEnemy(Player originPlayer, Clan origin, Clan target) throws CommandSyntaxException {
        clanManager.canEnemyThrow(origin, target);
        UtilServer.callEvent(new ClanEnemyEvent(originPlayer, origin, target));
    }
}
