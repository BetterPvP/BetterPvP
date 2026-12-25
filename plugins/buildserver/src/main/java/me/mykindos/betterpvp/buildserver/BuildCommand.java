package me.mykindos.betterpvp.buildserver;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;

/** {@code /builds open <name>} and {@code /builds new <name>}, for working without the mod. */
@Singleton
class BuildCommand implements Listener {

    private final BuildServerPlugin plugin;
    private final Builds builds;

    @Inject
    BuildCommand(BuildServerPlugin plugin, Builds builds) {
        this.plugin = plugin;
        this.builds = builds;
    }

    LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("builds")
                .requires(source -> source.getSender() instanceof Player player && Builders.isBuilder(player))
                .then(Commands.literal("open").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((context, suggestions) -> {
                            builds.getNames().stream().filter(name -> name.startsWith(suggestions.getRemainingLowerCase())).limit(50)
                                    .forEach(suggestions::suggest);
                            return suggestions.buildFuture();
                        })
                        .executes(context -> enter(context, builds::open, "buildserver.build.missing"))))
                .then(Commands.literal("new").then(Commands.argument("name", StringArgumentType.word())
                        .executes(context -> enter(context, builds::create, "buildserver.build.taken"))))
                .build();
    }

    /** Every command is also there under its plugin's name, such as {@code buildserver:builds}. Autocomplete leaves those out. */
    @EventHandler
    public void onCommandsSent(PlayerCommandSendEvent event) {
        event.getCommands().removeIf(name -> name.contains(":"));
    }

    /** Takes the sender into the build, or tells them the refusal when there is none to go to. */
    private int enter(CommandContext<CommandSourceStack> context, Function<String, CompletableFuture<Optional<World>>> action,
                      String refusal) {
        final Player player = (Player) context.getSource().getSender();
        final String name = StringArgumentType.getString(context, "name");
        if (!Builds.isName(name)) {
            tell(player, NamedTextColor.RED, "buildserver.build.bad-name", name);
            return 0;
        }
        tell(player, NamedTextColor.GREEN, "buildserver.build.opening", name);
        action.apply(name).whenComplete((world, error) -> {
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not open the build {}", name, error);
                tell(player, NamedTextColor.RED, "buildserver.build.failed", name);
            } else if (world.isEmpty()) {
                tell(player, NamedTextColor.RED, refusal, name);
            } else {
                player.teleportAsync(world.get().getSpawnLocation());
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    private static void tell(Player player, NamedTextColor color, String key, String name) {
        player.sendMessage(Component.translatable(key, color, Component.text(name)));
    }
}
