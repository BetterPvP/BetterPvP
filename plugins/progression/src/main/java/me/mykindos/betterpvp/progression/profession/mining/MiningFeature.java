package me.mykindos.betterpvp.progression.profession.mining;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.progression.profession.mining.commands.MiningCommand;
import me.mykindos.betterpvp.progression.profession.mining.commands.MiningExperienceCommand;
import me.mykindos.betterpvp.progression.profession.mining.item.DeepResonator;
import me.mykindos.betterpvp.progression.profession.mining.item.OreburstCharge;
import me.mykindos.betterpvp.progression.profession.mining.item.RunedPickaxe;
import me.mykindos.betterpvp.progression.profession.mining.item.TheRift;
import me.mykindos.betterpvp.progression.profession.mining.leaderboards.MiningOresMinedLeaderboard;
import me.mykindos.betterpvp.progression.profession.mining.listener.MiningListener;
import me.mykindos.betterpvp.progression.profession.mining.repository.MiningRepository;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Mining: ore experience, mining items, its commands and leaderboard.
 */
public final class MiningFeature implements Feature {

    private final MiningRepository miningRepository;
    private final List<Listener> listeners;
    private final List<Command> commands;
    private final List<Reloadable> reloadables;
    private final FeatureContent content;

    @Inject
    MiningFeature(MiningRepository miningRepository, MiningListener miningListener, MiningCommand miningCommand,
                  MiningExperienceCommand miningExperienceCommand,
                  MiningOresMinedLeaderboard miningOresMinedLeaderboard, DeepResonator deepResonator,
                  OreburstCharge oreburstCharge, RunedPickaxe runedPickaxe, TheRift theRift) {
        this.miningRepository = miningRepository;
        this.listeners = List.of(miningListener);
        this.commands = List.of(miningCommand, miningExperienceCommand);
        this.reloadables = List.of(deepResonator, oreburstCharge, runedPickaxe, theRift);
        this.content = FeatureContent.builder()
                .items(deepResonator, oreburstCharge, runedPickaxe, theRift)
                .leaderboards(miningOresMinedLeaderboard)
                .build();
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
        miningRepository.saveMinedBlocks(false);
    }

}
