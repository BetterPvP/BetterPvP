package me.mykindos.betterpvp.clans.commands.commands;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;

/**
 * {@link PlayerInput} of a command whose player is in a {@link Clan}.
 */
public class ClanInput extends PlayerInput {

    private final Clan clan;

    /**
     * @throws CommandSyntaxException if the executor is not a player, or is not in a clan
     */
    public ClanInput(CommandContext<CommandSourceStack> context, ClientManager clientManager, ClanManager clanManager) throws CommandSyntaxException {
        super(context, clientManager);
        this.clan = clanManager.getClanByPlayer(player())
                .orElseThrow(() -> ClanArgumentException.NOT_IN_A_CLAN_EXCEPTION.create(player().getName()));
    }

    public Clan clan() {
        return clan;
    }
}
