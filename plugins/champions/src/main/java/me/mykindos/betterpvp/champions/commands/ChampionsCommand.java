package me.mykindos.betterpvp.champions.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.stats.repository.ChampionsStatsRepository;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public class ChampionsCommand extends Command implements IConsoleCommand {

    @Inject
    ChampionsCommand(ReloadCommand reloadCommand, ValidateSubCommand validateSubCommand) {
        subCommands.add(reloadCommand);
        subCommands.add(validateSubCommand);
    }

    @Override
    public String getName() {
        return "champions";
    }

    @Override
    public String getDescription() {
        return "champions.command.champions.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

    }

    @Override
    public void execute(CommandSender sender, String[] args) {

    }

    @Override
    public Rank getRequiredRank() {
        return Rank.ADMIN;
    }

    @Singleton
    static class ReloadCommand extends Command implements IConsoleCommand {

        private final Champions champions;
        private final ChampionsSkillManager skillManager;
        private final BuildManager buildManager;
        private final TipManager tipManager;

        @Inject
        ReloadCommand(Champions champions, ChampionsSkillManager skillManager, BuildManager buildManager,
                      TipManager tipManager) {
            this.champions = champions;
            this.skillManager = skillManager;
            this.buildManager = buildManager;
            this.tipManager = tipManager;
        }

        @Override
        public String getName() {
            return "reload";
        }

        @Override
        public String getDescription() {
        return "champions.command.reload.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            execute(player, args);
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            champions.reload();
            champions.getReloadables().forEach(Reloadable::reload);

            champions.reloadCommands();
            skillManager.reloadSkills();
            buildManager.reloadBuilds();
            tipManager.reloadTips(champions);

            UtilMessage.message(sender, "core.prefix.champions", "champions.command.reloaded");
        }
    }

    @Singleton
    static class ValidateSubCommand extends Command implements IConsoleCommand {

        private final ClientManager clientManager;
        private final ChampionsStatsRepository stats;

        @Inject
        ValidateSubCommand(ClientManager clientManager, ChampionsStatsRepository stats) {
            this.clientManager = clientManager;
            this.stats = stats;
        }

        @Override
        public String getName() {
            return "validate";
        }

        @Override
        public String getDescription() {
        return "champions.command.validate.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            execute(player, args);
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            if (args.length < 2) return;
            boolean isValid = Boolean.parseBoolean(args[1]);
            clientManager.search().offline(args[0]).thenAcceptAsync(targetOptional -> {
                if (targetOptional.isPresent()) {
                    final Client targetClient = targetOptional.get();
                    stats.validate(targetClient, isValid);

                    UtilMessage.message(sender, "core.prefix.champions", "champions.command.invalidated", Component.text(targetClient.getName() + "'s", NamedTextColor.YELLOW));
                }

            });
        }
    }

    @Override
    public String getArgumentType(int arg) {
        return switch (arg) {
            case 1 -> ArgumentType.SUBCOMMAND.name();
            case 2 -> ArgumentType.PLAYER.name();
            default -> ArgumentType.BOOLEAN.name();
        };
    }
}
