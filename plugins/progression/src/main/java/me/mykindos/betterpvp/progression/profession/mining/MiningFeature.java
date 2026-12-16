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
import me.mykindos.betterpvp.progression.profession.mining.repository.MiningRepository;

/**
 * Mining: ore experience, mining items, its commands and leaderboard.
 */
public final class MiningFeature extends BaseFeature {

    private final MiningRepository miningRepository;

    @Inject
    MiningFeature(MiningRepository miningRepository, MiningListener miningListener, MiningCommand miningCommand,
                  MiningExperienceCommand miningExperienceCommand,
                  MiningOresMinedLeaderboard miningOresMinedLeaderboard, DeepResonator deepResonator,
                  OreburstCharge oreburstCharge, RunedPickaxe runedPickaxe, TheRift theRift) {
        this.miningRepository = miningRepository;
        listen(miningListener);
        command(miningCommand, miningExperienceCommand);
        reload(deepResonator, oreburstCharge, runedPickaxe, theRift);
        provide().items(deepResonator, oreburstCharge, runedPickaxe, theRift)
                .leaderboards(miningOresMinedLeaderboard);
    }

    @Override
    public void disable() {
        miningRepository.saveMinedBlocks(false);
    }

}
