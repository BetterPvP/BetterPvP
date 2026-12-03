package me.mykindos.betterpvp.progression.profession.fishing;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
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
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Fishing: catches, baits, Sharkbait, its commands and leaderboards.
 */
public final class FishingFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final List<Reloadable> reloadables;
    private final FeatureContent content;
    private final FishingRepository fishingRepository;

    @Inject
    FishingFeature(FishingCatchLootListener fishingCatchLootListener, FishingListener fishingListener,
                   Sharkbait sharkbait, SharkbaitAuraAbility sharkbaitAuraAbility, FishingCommand fishingCommand,
                   FishingExperienceCommand fishingExperienceCommand, BiggestFishLeaderboard biggestFishLeaderboard,
                   FishingCountLeaderboard fishingCountLeaderboard, FishingWeightLeaderboard fishingWeightLeaderboard,
                   EventBaitItem eventBaitItem, LuckyBaitItem luckyBaitItem, SpeedyBaitItem speedyBaitItem,
                   FishingExperienceTip fishingExperienceTip, FishingHandler fishingHandler,
                   FishingRepository fishingRepository) {
        this.listeners = List.of(fishingCatchLootListener, fishingListener, sharkbaitAuraAbility);
        this.commands = List.of(fishingCommand, fishingExperienceCommand);
        this.reloadables = List.of(fishingHandler, eventBaitItem, luckyBaitItem, speedyBaitItem, sharkbait);
        this.content = FeatureContent.builder()
                .items(eventBaitItem, luckyBaitItem, speedyBaitItem, sharkbait)
                .leaderboards(biggestFishLeaderboard, fishingCountLeaderboard, fishingWeightLeaderboard)
                .tips(fishingExperienceTip)
                .build();
        this.fishingRepository = fishingRepository;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return reloadables;
    }

    @Override
    public FeatureContent content() {
        return content;
    }

    @Override
    public void disable() {
        fishingRepository.saveAllFish(false);
    }

}
