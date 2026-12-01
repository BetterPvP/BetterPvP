package me.mykindos.betterpvp.core.command.commands.qol;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.annotations.WithReflection;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.List;

@Singleton
public class GamemodeCommand extends Command {

    @WithReflection
    @Inject
    GamemodeCommand() {
        aliases.add("gm");
        subCommands.addAll(List.of(new SurvivalSubCommand(), new CreativeSubCommand(), new AdventureSubCommand(),
                new SpectatorSubCommand()));
    }

    @Override
    public String getName() {
        return "gamemode";
    }

    @Override
    public String getDescription() {
        return "core.command.gamemode.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        UtilMessage.message(player, "core.prefix.command", "core.command.gamemode.invalid");
    }

    private static class SurvivalSubCommand extends Command {

        public SurvivalSubCommand() {
            aliases.add("s");
            aliases.add("0");
        }

        @Override
        public String getName() {
            return "survival";
        }

        @Override
        public String getDescription() {
        return "core.command.survival.description";
    }

        @Override
        public void execute(Player player, Client client, String[] args) {
            player.setGameMode(GameMode.SURVIVAL);
        }
    }

    private static class CreativeSubCommand extends Command {

        public CreativeSubCommand() {
            aliases.add("c");
            aliases.add("1");
        }

        @Override
        public String getName() {
            return "creative";
        }

        @Override
        public String getDescription() {
        return "core.command.creative.description";
    }

        @Override
        public void execute(Player player, Client client, String[] args) {
            player.setGameMode(GameMode.CREATIVE);
        }
    }

    private static class AdventureSubCommand extends Command {

        public AdventureSubCommand() {
            aliases.add("a");
            aliases.add("2");
        }

        @Override
        public String getName() {
            return "adventure";
        }

        @Override
        public String getDescription() {
        return "core.command.adventure.description";
    }

        @Override
        public void execute(Player player, Client client, String[] args) {
            player.setGameMode(GameMode.ADVENTURE);
        }
    }

    private static class SpectatorSubCommand extends Command {

        public SpectatorSubCommand() {
            aliases.add("sp");
            aliases.add("3");
        }

        @Override
        public String getName() {
            return "spectator";
        }

        @Override
        public String getDescription() {
        return "core.command.spectator.description";
    }

        @Override
        public void execute(Player player, Client client, String[] args) {
            player.setGameMode(GameMode.SPECTATOR);
        }

    }

}
