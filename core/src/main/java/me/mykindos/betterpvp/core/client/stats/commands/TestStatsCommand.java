package me.mykindos.betterpvp.core.client.stats.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.display.start.StartStatMenu;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.utilities.model.IStringName;
import org.bukkit.entity.Player;

@Singleton
@CustomLog
public class TestStatsCommand extends BrigadierCommand implements IStringName {
    private final RealmManager realmManager;

    @Inject
    public TestStatsCommand(ClientManager clientManager, RealmManager realmManager) {
        super(clientManager, "statsmenu", "core.command.test-stats.description");
        this.realmManager = realmManager;
        playerOnly(input -> execute(input.player(), input.client()));
    }

    private void execute(Player player, Client client, String... args) {
        new StartStatMenu(client, null, StatFilterType.ALL, null, realmManager).show(player);
    }
}
