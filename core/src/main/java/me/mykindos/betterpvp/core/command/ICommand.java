package me.mykindos.betterpvp.core.command;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Deprecated(since = "2025.3.4")
/**
 * @deprecated
 */
public interface ICommand {

    String getName();

    List<String> getAliases();

    /**
     * The command's description. Implementations return a translation key (resolved per-viewer via
     * {@link #getDescriptionComponent()}); the raw key is used for the Bukkit command registration,
     * where it is resolved to English server-side.
     */
    String getDescription();

    /**
     * The localized command description as a component, resolved per-viewer when rendered.
     */
    default Component getDescriptionComponent() {
        return Translations.component(getDescription());
    }

    void execute(Player player, Client client, String... args);

    default void process(Player player, Client client, String... args) {
        execute(player, client, args);
    }

    Rank getRequiredRank();

    void setRequiredRank(Rank rank);

    default boolean informInsufficientRank() {
        return true;
    }

    boolean isEnabled();

    void setEnabled(boolean enabled);

    Optional<ICommand> getSubCommand(String name);

    List<ICommand> getSubCommands();

    default boolean showTabCompletion(CommandSender sender) {
        return true;
    }

    default List<String> processTabComplete(CommandSender sender, String[] args) {
        List<String> tabCompletions = new ArrayList<>();
        if (args.length == 0) return tabCompletions;

        switch (getArgumentType(args.length)) {
            case "PLAYER" -> tabCompletions.addAll(Bukkit.getOnlinePlayers().stream()
                    .filter(player -> !(player.isOp() && player.hasPotionEffect(PotionEffectType.INVISIBILITY)))
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[args.length - 1].toLowerCase()))
                    .toList());
            case "POSITION_X" ->
                    tabCompletions.add(sender instanceof Player player ? player.getLocation().getX() + "" : "0");
            case "POSITION_Y" ->
                    tabCompletions.add(sender instanceof Player player ? player.getLocation().getY() + "" : "0");
            case "POSITION_Z" ->
                    tabCompletions.add(sender instanceof Player player ? player.getLocation().getZ() + "" : "0");
            case "BOOLEAN" -> tabCompletions.addAll(List.of("true", "false"));
            default -> {
                // Other argument types have no completions
            }
        }


        return tabCompletions;

    }

    default String getArgumentType(int argCount) {
        return ArgumentType.SUBCOMMAND.name();
    }

    enum ArgumentType {
        NONE,
        SUBCOMMAND,
        PLAYER,
        POSITION_X,
        POSITION_Y,
        POSITION_Z,
        WORLD,
        BOOLEAN,
        CUSTOMITEM,
        ITEMUUID
    }

}
