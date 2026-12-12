package me.mykindos.betterpvp.progression.profession.fishing;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.progression.profession.fishing.bait.EventBaitItem;
import me.mykindos.betterpvp.progression.profession.fishing.bait.LuckyBaitItem;
import me.mykindos.betterpvp.progression.profession.fishing.bait.SpeedyBaitItem;
import me.mykindos.betterpvp.progression.profession.fishing.commands.FishingCommand;
import me.mykindos.betterpvp.progression.profession.fishing.commands.FishingExperienceCommand;
import me.mykindos.betterpvp.progression.profession.fishing.leaderboards.BiggestFishLeaderboard;
import me.mykindos.betterpvp.progression.profession.fishing.leaderboards.FishingCountLeaderboard;
import me.mykindos.betterpvp.progression.profession.fishing.leaderboards.FishingWeightLeaderboard;
import me.mykindos.betterpvp.progression.profession.fishing.legendaries.Sharkbait;
import me.mykindos.betterpvp.progression.profession.fishing.legendaries.SharkbaitAuraAbility;
import me.mykindos.betterpvp.progression.profession.fishing.listener.FishingCatchLootListener;
import me.mykindos.betterpvp.progression.profession.fishing.listener.FishingListener;
import me.mykindos.betterpvp.progression.profession.fishing.repository.FishingRepository;
import me.mykindos.betterpvp.progression.tips.tips.FishingExperienceTip;

/**
 * Fishing: catches, baits, Sharkbait, its commands and leaderboards.
 */
public final class FishingFeature extends BaseFeature {

    private final FishingRepository fishingRepository;

    @Inject
    FishingFeature(FishingCatchLootListener fishingCatchLootListener, FishingListener fishingListener,
                   Sharkbait sharkbait, SharkbaitAuraAbility sharkbaitAuraAbility, FishingCommand fishingCommand,
                   FishingExperienceCommand fishingExperienceCommand, BiggestFishLeaderboard biggestFishLeaderboard,
                   FishingCountLeaderboard fishingCountLeaderboard, FishingWeightLeaderboard fishingWeightLeaderboard,
                   EventBaitItem eventBaitItem, LuckyBaitItem luckyBaitItem, SpeedyBaitItem speedyBaitItem,
                   FishingExperienceTip fishingExperienceTip, FishingHandler fishingHandler,
                   FishingRepository fishingRepository) {
        listen(fishingCatchLootListener, fishingListener, sharkbaitAuraAbility);
        command(fishingCommand, fishingExperienceCommand);
        reload(fishingHandler, eventBaitItem, luckyBaitItem, speedyBaitItem, sharkbait);
        provide().items(eventBaitItem, luckyBaitItem, speedyBaitItem, sharkbait)
                .leaderboards(biggestFishLeaderboard, fishingCountLeaderboard, fishingWeightLeaderboard)
                .tips(fishingExperienceTip);
        this.fishingRepository = fishingRepository;
    }

    @Override
    public void disable() {
        fishingRepository.saveAllFish(false);
    }

}
