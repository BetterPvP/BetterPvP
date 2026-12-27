package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.ArgumentException;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.delayedactions.events.ClanStuckTeleportEvent;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Optional;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierStuckCommand extends ClanBrigadierCommand {
    private final CooldownManager cooldownManager;

    @Inject
    protected BrigadierStuckCommand(ClientManager clientManager, ClanManager clanManager, CooldownManager cooldownManager) {
        super(clientManager, clanManager, "stuck", "clans.command.stuck.description");
        this.cooldownManager = cooldownManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) throws CommandSyntaxException {
        Player executor = input.player();

        if (!cooldownManager.use(executor, getName(), 5, false, true)) {
            throw ArgumentException.COMMAND_ON_COOLDOWN.create(cooldownManager.getAbilityRecharge(executor, getName()).getRemaining());
        }

        Optional<Clan> territoryOptional = clanManager.getClanByLocation(executor.getLocation());
        if (territoryOptional.isEmpty()) {
            throw ClanArgumentException.NOT_ON_CLAIMED_TERRITORY.create();
        }

        Location nearestWilderness = clanManager.closestWilderness(executor).orElseThrow(ClanArgumentException.NO_NEARBY_WILDERNESS::create);

        UtilServer.callEvent(new ClanStuckTeleportEvent(executor, () -> executor.teleportAsync(nearestWilderness)));
    }
}
