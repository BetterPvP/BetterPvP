package me.mykindos.betterpvp.clans.commands.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.core.vault.restriction.ClanVaultRestrictions;
import me.mykindos.betterpvp.clans.commands.BrigadierClansCommandLoader;
import me.mykindos.betterpvp.clans.commands.ClansCommandLoader;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * {@code /clans reload} reloads Clans' config, reloadables, tips, vault restrictions and commands.
 */
@Singleton
public class ClansCommand extends BrigadierCommand {

    private final Clans clans;
    private final ClansCommandLoader commandLoader;
    private final BrigadierClansCommandLoader brigadierClansCommandLoader;
    private final TipManager tipManager;
    private final ClanVaultRestrictions clanVaultRestrictions;

    @Inject
    public ClansCommand(ClientManager clientManager, Clans clans, ClansCommandLoader commandLoader,
                        BrigadierClansCommandLoader brigadierClansCommandLoader, TipManager tipManager,
                        ClanVaultRestrictions clanVaultRestrictions) {
        super(clientManager, "clans", "clans.command.clans.description");
        this.clans = clans;
        this.commandLoader = commandLoader;
        this.brigadierClansCommandLoader = brigadierClansCommandLoader;
        this.tipManager = tipManager;
        this.clanVaultRestrictions = clanVaultRestrictions;
        anySender(this::reload, literal("reload"));
    }

    private void reload(CommandInput input) {
        clans.reload();
        clans.getReloadables().forEach(Reloadable::reload);

        brigadierClansCommandLoader.reload();
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
        commandLoader.reload(clans.getClass().getPackageName());
        tipManager.reloadTips(clans);
        clanVaultRestrictions.reload();

        UtilMessage.message(input.sender(), "clans.prefix", "clans.command.clans.reload.success");
    }
}
