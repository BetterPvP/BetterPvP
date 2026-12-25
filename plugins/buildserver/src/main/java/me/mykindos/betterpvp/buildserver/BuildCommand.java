package me.mykindos.betterpvp.buildserver;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Locale;
import java.util.function.BiConsumer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;

/** {@code /builds open <name>} and {@code /builds new <name>}, for working without the mod. */
@Singleton
class BuildCommand implements Listener {

    private final Builds builds;
    private final BuildEntrance entrance;

    @Inject
    BuildCommand(Builds builds, BuildEntrance entrance) {
        this.builds = builds;
        this.entrance = entrance;
    }

    LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("builds")
                .requires(source -> source.getSender() instanceof Player player && Builders.isBuilder(player))
                .then(Commands.literal("open").then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests((context, suggestions) -> {
                            builds.getNames().stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(suggestions.getRemainingLowerCase())).limit(50)
                                    .forEach(suggestions::suggest);
                            return suggestions.buildFuture();
                        })
                        .executes(context -> enter(context, entrance::open))))
                .then(Commands.literal("new").then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(context -> enter(context, (player, name) -> entrance.create(player, name, null)))))
                .build();
    }

    /** Every command is also there under its plugin's name, such as {@code buildserver:builds}. Autocomplete leaves those out. */
    @EventHandler
    public void onCommandsSent(PlayerCommandSendEvent event) {
        event.getCommands().removeIf(name -> name.contains(":"));
    }

    private int enter(CommandContext<CommandSourceStack> context, BiConsumer<Player, String> entrance) {
        entrance.accept((Player) context.getSource().getSender(), StringArgumentType.getString(context, "name").strip());
        return Command.SINGLE_SUCCESS;
    }
}
