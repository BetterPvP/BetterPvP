package me.mykindos.betterpvp.progression.profession.mining;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.progression.profession.mining.commands.MiningCommand;
import me.mykindos.betterpvp.progression.profession.mining.commands.MiningExperienceCommand;
import me.mykindos.betterpvp.progression.profession.mining.item.DeepResonator;
import me.mykindos.betterpvp.progression.profession.mining.item.OreburstCharge;
import me.mykindos.betterpvp.progression.profession.mining.item.RunedPickaxe;
import me.mykindos.betterpvp.progression.profession.mining.item.TheRift;
import me.mykindos.betterpvp.progression.profession.mining.leaderboards.MiningOresMinedLeaderboard;
import me.mykindos.betterpvp.progression.profession.mining.listener.MiningListener;

/**
 * Mining: ore experience, mining items, its commands and leaderboard.
 */
public final class MiningFeature extends BaseFeature {

    @Inject
    MiningFeature(MiningListener miningListener, MiningCommand miningCommand,
                  MiningExperienceCommand miningExperienceCommand,
                  MiningOresMinedLeaderboard miningOresMinedLeaderboard, DeepResonator deepResonator,
                  OreburstCharge oreburstCharge, RunedPickaxe runedPickaxe, TheRift theRift) {
        listen(miningListener);
        command(miningCommand, miningExperienceCommand);
        reload(deepResonator, oreburstCharge, runedPickaxe, theRift);
        provide().items(deepResonator, oreburstCharge, runedPickaxe, theRift)
                .leaderboards(miningOresMinedLeaderboard);
    }

}
