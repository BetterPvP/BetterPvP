package me.mykindos.betterpvp.core.combat.stats.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.stats.model.CombatStatsListener;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.stats.repository.StatsRepository;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletableFuture;

@Singleton
public class GlobalCombatListener extends CombatStatsListener<GlobalCombatData> {

    private final GlobalCombatStatsRepository repository;

    @Inject
    GlobalCombatListener(DamageLogManager logManager, GlobalCombatStatsRepository repository, GlobalCombatLeaderboard leaderboard) {
        super(logManager, leaderboard);
        this.repository = repository;
    }

    @UpdateEvent(delay = 60_000 * 3) // save async every 3 minutes
    public void onUpdate() {
        repository.saveAll(true);
    }

    @Override
    protected StatsRepository<GlobalCombatData> getAssignedRepository() {
        return repository;
    }

    @Override
    protected CompletableFuture<GlobalCombatData> getCombatData(Player player) {
        return getAssignedRepository().getDataAsync(player.getUniqueId());
    }
}
