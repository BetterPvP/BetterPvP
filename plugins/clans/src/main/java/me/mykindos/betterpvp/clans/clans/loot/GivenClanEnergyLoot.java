package me.mykindos.betterpvp.clans.clans.loot;

import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.EnergyItem;
import me.mykindos.betterpvp.core.loot.LootContext;
import me.mykindos.betterpvp.core.loot.ReplacementStrategy;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.function.Supplier;

@EqualsAndHashCode(callSuper = true)
public final class GivenClanEnergyLoot extends ClanEnergyLoot<Map<Clan, Integer>> {

    // A supplier, because loot tables are read before the clans are loaded
    @EqualsAndHashCode.Exclude
    private final Supplier<ClanManager> clanManager;

    GivenClanEnergyLoot(Supplier<ClanManager> clanManager, EnergyItem energyType, ReplacementStrategy replacementStrategy, Predicate<LootContext> condition, int minAmount, int maxAmount, boolean autoDeposit) {
        super(energyType, replacementStrategy, condition, minAmount, maxAmount, autoDeposit);
        this.clanManager = clanManager;
    }

    @Override
    protected Map<Clan, Integer> award(LootContext context) {
        final ClanManager clanManager = this.clanManager.get();
        Map<Clan, Integer> results = new HashMap<>();
        context.getSession().getAudience().forEachAudience(audience -> {
            if (!(audience instanceof Player player)) {
                return;
            }
            clanManager.getClanByPlayer(player).ifPresent(clan -> {
                int amount = (minAmount == maxAmount) ? minAmount : ThreadLocalRandom.current().nextInt(minAmount, maxAmount + 1);
                clan.grantEnergy(player, amount, context.getSource().getDisplayName());
                results.merge(clan, amount, Integer::sum);
            });
        });
        return results;
    }
}
