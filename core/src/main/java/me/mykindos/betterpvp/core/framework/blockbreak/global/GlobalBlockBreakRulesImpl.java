package me.mykindos.betterpvp.core.framework.blockbreak.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakRule;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@BPvPListener
@Singleton
public class GlobalBlockBreakRulesImpl implements GlobalBlockBreakRules, Listener {

    private final ConcurrentHashMap<UUID, List<BlockBreakRule>> rulesByPlayer = new ConcurrentHashMap<>();

    @Inject
    GlobalBlockBreakRulesImpl() {
    }

    @Override
    public void addRule(@NotNull UUID playerId, @NotNull BlockBreakRule rule) {
        rulesByPlayer.compute(playerId, (id, existing) -> {
            final List<BlockBreakRule> list = existing == null ? new ArrayList<>() : existing;
            list.add(rule);
            return list;
        });
    }

    @Override
    public void removeRule(@NotNull UUID playerId, @NotNull BlockBreakRule rule) {
        rulesByPlayer.computeIfPresent(playerId, (id, list) -> {
            list.remove(rule);
            return list.isEmpty() ? null : list;
        });
    }

    @Override
    public void clear(@NotNull UUID playerId) {
        rulesByPlayer.remove(playerId);
    }

    @Override
    public @NotNull List<BlockBreakRule> getRules(@NotNull UUID playerId) {
        final List<BlockBreakRule> list = rulesByPlayer.get(playerId);
        return list == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(list));
    }

    @Override
    public Optional<BlockBreakRule> resolve(@NotNull Player player, @NotNull Block block) {
        final List<BlockBreakRule> list = rulesByPlayer.get(player.getUniqueId());
        if (list == null) return Optional.empty();
        // snapshot to avoid CME if mutation happens mid-iteration
        for (BlockBreakRule r : new ArrayList<>(list)) {
            if (r.matcher().matches(block) && r.condition().test(player)) return Optional.of(r);
        }
        return Optional.empty();
    }

    @Override
    public @NotNull List<BlockBreakRule> resolveAll(@NotNull Player player, @NotNull Block block) {
        final List<BlockBreakRule> list = rulesByPlayer.get(player.getUniqueId());
        if (list == null) return List.of();
        final List<BlockBreakRule> matched = new ArrayList<>();
        for (BlockBreakRule r : new ArrayList<>(list)) {
            if (r.matcher().matches(block) && r.condition().test(player)) matched.add(r);
        }
        return matched;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clear(event.getPlayer().getUniqueId());
    }
}
