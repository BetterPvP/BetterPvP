package me.mykindos.betterpvp.core.client.gamer;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.gamer.commands.BalanceCommand;
import me.mykindos.betterpvp.core.client.gamer.commands.ProtectionCommand;
import me.mykindos.betterpvp.core.client.gamer.commands.SetProtectionCommand;
import me.mykindos.betterpvp.core.client.gamer.listeners.GamerProtectionListener;
import me.mykindos.betterpvp.core.client.gamer.repository.GamerBossBarListener;
import me.mykindos.betterpvp.core.client.gamer.repository.GamerListener;
import me.mykindos.betterpvp.core.client.gamer.repository.GamerStatListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * A player's gamer: their properties and balance, boss bars, the stats kept on it, new-player protection, and the
 * balance and protection commands.
 */
public final class GamersFeature extends BaseFeature {

    @Inject
    GamersFeature(GamerListener gamer, GamerBossBarListener bossBar, GamerProtectionListener protection,
                  GamerStatListener stats, BalanceCommand balance, ProtectionCommand protectionCommand,
                  SetProtectionCommand setProtection) {
        listen(gamer, bossBar, protection, stats);
        command(balance, protectionCommand, setProtection);
    }
}
