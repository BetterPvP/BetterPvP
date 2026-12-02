package me.mykindos.betterpvp.clans.combat;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanDominance;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.clans.pillage.PillageConfig;
import me.mykindos.betterpvp.clans.clans.repository.ClanHistoryStore;
import me.mykindos.betterpvp.core.combat.events.KillContributionEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Objects;

@Singleton
public class ClansKillListener implements Listener {

    private final ClanManager clanManager;
    private final ClanHistoryStore history;
    private final TypedConfig<PillageConfig> pillageConfig;
    private final ClanDominance clanDominance;

    @Inject
    ClansKillListener(ClanManager clanManager, ClanHistoryStore history, TypedConfig<PillageConfig> pillageConfig,
                      ClanDominance clanDominance) {
        this.clanManager = clanManager;
        this.history = history;
        this.pillageConfig = pillageConfig;
        this.clanDominance = clanDominance;
    }


    @EventHandler(priority = EventPriority.HIGH)
    public void onClanKill(KillContributionEvent event) {

        Clan killerClan = clanManager.getClanByPlayer(event.getKiller()).orElse(null);
        Clan victimClan = clanManager.getClanByPlayer(event.getVictim()).orElse(null);


        if (killerClan == null && victimClan == null) {
            return;
        }
        double dominance = 0;

        if (clanManager.getRelation(killerClan, victimClan).equals(ClanRelation.ENEMY)) {
            //a null clan cannot be an enemy of a valid Clan
            if ((!Objects.requireNonNull(killerClan).isNoDominanceCooldownActive() && !Objects.requireNonNull(victimClan).isNoDominanceCooldownActive()) || !pillageConfig.get().isProtection()) {
                dominance = clanDominance.getDominanceForKill(killerClan.getSquadCount(),
                        Objects.requireNonNull(victimClan).getSquadCount());
            }
        }

        double finalDominance = dominance;
        event.getSavePromise().thenAccept(v -> {
            history.addClanKill(event.getKillId(), killerClan, victimClan, finalDominance);
        });

    }
}
