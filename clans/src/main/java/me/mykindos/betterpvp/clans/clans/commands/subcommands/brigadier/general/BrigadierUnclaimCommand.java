package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.events.ChunkUnclaimEvent;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.ArgumentException;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

import java.util.Optional;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierUnclaimCommand extends ClanBrigadierCommand {
    @Inject
    protected BrigadierUnclaimCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "unclaim", "clans.command.unclaim.description");
        playerOnly(this::run);
    }

    private void run(PlayerInput input) throws CommandSyntaxException {
        final Player executor = input.player();
        final Optional<Clan> locationClanOptional = clanManager.getClanByLocation(executor.getLocation());
        if (locationClanOptional.isEmpty()) {
            throw ClanArgumentException.NOT_ON_CLAIMED_TERRITORY.create();
        }
        final Clan locationClan = locationClanOptional.get();
        //administrating clients can always unclaim territory
        if (senderIsAdministrating(input.context().getSource())) {
            UtilServer.callEvent(new ChunkUnclaimEvent(executor, locationClan));
            return;
        }
        final Clan executorClan = getClanByExecutor(input.context());
        //non-standard unclaim
        if (!executorClan.equals(locationClan)) {
            clanManager.canUnclaimOtherThrow(executor, locationClan);

            UtilServer.callEvent(new ChunkUnclaimEvent(executor, locationClan));

            return;
        }

        //must have admin or leader
        if (!executorClan.getMember(executor.getUniqueId()).hasRank(ClanMember.MemberRank.ADMIN)) {
            throw ArgumentException.INSUFFICIENT_PERMISSION.create();
        }

        clanManager.canUnclaimOwnThrow(executor, executorClan);
        UtilServer.callEvent(new ChunkUnclaimEvent(executor, locationClan));
    }

    @Override
    public boolean requirement(CommandSourceStack source) {
        return super.requirement(source) && (executorHasAClan(source) || senderIsAdministrating(source));
    }
}
