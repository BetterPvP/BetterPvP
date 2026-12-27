package me.mykindos.betterpvp.progression.profession.mining.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.progression.profession.ProfessionExperienceCommand;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;

/**
 * {@code /miningexp set <player> <experience>}.
 */
@Singleton
public class MiningExperienceCommand extends ProfessionExperienceCommand {

    @Inject
    public MiningExperienceCommand(ClientManager clientManager, MiningHandler miningHandler, ProfessionProfileManager professionProfileManager) {
        super(clientManager, "miningexp", "progression.command.mining-experience.description", miningHandler, professionProfileManager, "core.prefix.mining", "progression.command.miningexp.set");
    }
}
