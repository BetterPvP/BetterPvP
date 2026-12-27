package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Optional;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ChunkClaimEvent;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierClaimCommand extends BrigadierClanSubCommand {
    @Inject
    protected BrigadierClaimCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "claim", "clans.command.claim.description");
        this.getAliases().add("c");
        clanOnly(this::run);
    }

    private void run(ClanInput input) throws CommandSyntaxException {
        final Player executor = input.player();
        final Clan executorClan = input.clan();
        final Chunk chunk = executor.getChunk();

        if (senderIsAdministrating(input.context().getSource())) {
            final Optional<Clan> locationClanOptional = clanManager.getClanByChunk(chunk);
            if (locationClanOptional.isPresent()) {
                final Clan locationClan = locationClanOptional.get();
                throw ClanArgumentException.CLAN_ALREADY_CLAIMS_TERRITORY.create(locationClan);
            }
            clientManager.sendMessageToRank("clans.prefix",
                    Translations.component("clans.command.clan.claim.force-mod-notification",
                            Component.text(input.sender().getName(), NamedTextColor.YELLOW),
                            Component.text(executorClan.getName(), NamedTextColor.YELLOW)),
                    Rank.HELPER);
        } else {
            clanManager.canClaimThrow(executor, executorClan, chunk);
        }

        UtilServer.callEvent(new ChunkClaimEvent(executor, executorClan));
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }
}
