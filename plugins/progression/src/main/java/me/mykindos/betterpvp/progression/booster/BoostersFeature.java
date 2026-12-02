package me.mykindos.betterpvp.progression.booster;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.progression.booster.commands.BoosterCommand;
import me.mykindos.betterpvp.progression.booster.item.ProfessionExpBooster;
import me.mykindos.betterpvp.progression.booster.item.ProfessionExpBoosterOneHour;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Profession experience boosters.
 */
public final class BoostersFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final FeatureContent content;

    @Inject
    BoostersFeature(BoosterListener boosterListener, BoosterCommand boosterCommand,
                    ProfessionExpBooster professionExpBooster,
                    ProfessionExpBoosterOneHour professionExpBoosterOneHour) {
        this.listeners = List.of(boosterListener);
        this.commands = List.of(boosterCommand);
        this.content = FeatureContent.builder()
                .items(professionExpBooster, professionExpBoosterOneHour)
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
    public FeatureContent content() {
        return content;
    }

}
