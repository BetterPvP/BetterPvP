package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;

import java.util.Collection;
import java.util.List;

/**
 * Skill augments: the launch Augment Crystals and the {@code /augments} staff command that hands them out.
 */
public final class AugmentsFeature implements Feature {

    private final SkillAugmentRegistry registry;
    private final AugmentsCommand command;

    @Inject
    AugmentsFeature(SkillAugmentRegistry registry, AugmentsCommand command) {
        this.registry = registry;
        this.command = command;
    }

    @Override
    public Collection<Command> commands() {
        return List.of(command);
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(registry);
    }

    @Override
    public void enable() {
        registry.registerLaunchAugments();
    }

}
