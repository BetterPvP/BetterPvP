package me.mykindos.betterpvp.progression.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.command.SubCommand;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.commands.loader.ProgressionCommandLoader;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

@Singleton
public class ProgressionCommand extends Command implements IConsoleCommand {

    public ProgressionCommand() {
        aliases.add("progression");
    }

    @Override
    public String getName() {
        return "progression";
    }

    @Override
    public String getDescription() {
        return "progression.command.progression.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {}

    @Override
    public void execute(CommandSender sender, String[] args) {}

    @Override
    public Rank getRequiredRank() {
        return Rank.ADMIN;
    }

    @Singleton
    @SubCommand(ProgressionCommand.class)
    private static class ReloadCommand extends Command implements IConsoleCommand {

        private final Progression progression;
        private final ProgressionCommandLoader commandLoader;
        private final ProfessionNodeManager professionNodeManager;
        private final FishingHandler fishingHandler;
        private final MiningHandler miningHandler;
        private final WoodcuttingHandler woodcuttingHandler;
        private final ProfessionProfileManager profileManager;
        private final ClientManager clientManager;

        @Inject
        ReloadCommand(Progression progression, ProgressionCommandLoader commandLoader,
                      ProfessionNodeManager professionNodeManager, FishingHandler fishingHandler,
                      MiningHandler miningHandler, WoodcuttingHandler woodcuttingHandler,
                      ProfessionProfileManager profileManager, ClientManager clientManager) {
            this.progression = progression;
            this.commandLoader = commandLoader;
            this.professionNodeManager = professionNodeManager;
            this.fishingHandler = fishingHandler;
            this.miningHandler = miningHandler;
            this.woodcuttingHandler = woodcuttingHandler;
            this.profileManager = profileManager;
            this.clientManager = clientManager;
        }

        @Override
        public String getName() {
            return "reload";
        }

        @Override
        public String getDescription() {
        return "progression.command.reload.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            execute(player, args);
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            progression.reload();
            progression.getReloadables().forEach(Reloadable::reload);

            commandLoader.reload(progression.getClass().getPackageName());
            professionNodeManager.reload();
            fishingHandler.loadConfig();
            woodcuttingHandler.loadConfig();
            miningHandler.loadConfig();

            for (Client client : clientManager.getOnline()) {
                profileManager.loadProfile(UUID.fromString(client.getUuid()));
            }

            UtilMessage.message(sender, "core.prefix.progression", "progression.command.progression.reload-success");
        }
    }

}
