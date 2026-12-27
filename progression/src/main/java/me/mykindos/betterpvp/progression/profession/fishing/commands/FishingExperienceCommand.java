package me.mykindos.betterpvp.progression.profession.fishing.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.progression.profession.ProfessionExperienceCommand;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;

/**
 * {@code /fishingexp set <player> <experience>}.
 */
@Singleton
public class FishingExperienceCommand extends ProfessionExperienceCommand {

    @Inject
    public FishingExperienceCommand(ClientManager clientManager, FishingHandler fishingHandler, ProfessionProfileManager professionProfileManager) {
        super(clientManager, "fishingexp", "progression.command.fishing-experience.description", fishingHandler, professionProfileManager, "core.prefix.fishing", "progression.command.fishingexp.set");
    }
}
