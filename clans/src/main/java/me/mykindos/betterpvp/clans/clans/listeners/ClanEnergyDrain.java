package me.mykindos.betterpvp.clans.clans.listeners;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.protocol.ClanCounters;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Drains the energy of every clan with nobody online anywhere on the network.
 * <p>
 * Every server holds every clan and runs this, so each asks the writer to drain a clan for the current period and the
 * Clans service drains it once. Only the server whose request drained it hears the energy left, and that server alone
 * disbands a clan that ran out.
 */
@CustomLog
@Singleton
public class ClanEnergyDrain {

    private final Clans clans;
    private final ClanManager clanManager;
    private final ClanWriter writer;
    private final NetworkRoster roster;

    @Inject
    ClanEnergyDrain(@NotNull Clans clans, @NotNull ClanManager clanManager, @NotNull ClanWriter writer,
                    @NotNull NetworkRoster roster) {
        this.clans = clans;
        this.clanManager = clanManager;
        this.writer = writer;
        this.roster = roster;
    }

    /** Drains for the period {@code epochMillis} falls in. */
    public void drain(long epochMillis) {
        final long period = ClanCounters.drainPeriod(epochMillis);
        roster.online().whenComplete((online, error) -> {
            if (error != null) {
                // Draining a clan whose members might be online is worse than skipping a period.
                log.warn("Skipped draining clan energy, as who is online could not be asked", error).submit();
                return;
            }
            final Set<UUID> players = online.stream().map(PlayerWhereabouts::getPlayer).collect(Collectors.toSet());
            UtilServer.runTask(clans, () -> drainOffline(players, period));
        });
    }

    private void drainOffline(@NotNull Set<UUID> online, long period) {
        for (Clan clan : List.copyOf(clanManager.getObjects().values())) {
            if (clan.getMembers().stream().anyMatch(member -> online.contains(member.getUuid()))) {
                continue;
            }
            writer.drainEnergy(clan, period).thenAccept(left -> left.ifPresent(energy ->
                    UtilServer.runTask(clans, () -> settle(clan, energy))));
        }
    }

    private void settle(@NotNull Clan clan, int energy) {
        if (energy <= 0) {
            UtilServer.callEvent(new ClanDisbandEvent(null, clan));
        } else if (energy - ClanCounters.energyDrain(clan.getTerritory().size()) <= 0) {
            clan.messageClan("clans.energy.low-warning", null, null, true);
        }
    }
}
