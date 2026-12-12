package me.mykindos.betterpvp.proxy.maintenance;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * {@code /maintenance [status|on|off]} and {@code /maintenance <allow|staff> <add|remove> <name>}.
 * <p>
 * Staff, and anyone with {@code betterpvp.maintenance}, can turn maintenance on and off and change the allow list.
 * The staff list needs {@code betterpvp.maintenance.staff}, which the console always has.
 */
public class MaintenanceCommand implements SimpleCommand {

    private final Object plugin;
    private final ProxyServer proxy;
    private final MaintenanceStore store;
    private final MaintenanceState state;
    private final Logger logger;

    public MaintenanceCommand(Object plugin, ProxyServer proxy, MaintenanceStore store, MaintenanceState state,
                              Logger logger) {
        this.plugin = plugin;
        this.proxy = proxy;
        this.store = store;
        this.state = state;
        this.logger = logger;
    }

    @Override
    public void execute(Invocation invocation) {
        final CommandSource source = invocation.source();
        final String[] args = invocation.arguments();
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            source.sendMessage(status());
            return;
        }
        if (!isStaff(source)) {
            source.sendMessage(Component.translatable("proxy.maintenance.no-permission"));
            return;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "on" -> change(source, () -> store.setEnabled(true), Component.translatable("proxy.maintenance.on"));
            case "off" -> change(source, () -> store.setEnabled(false), Component.translatable("proxy.maintenance.off"));
            case "allow" -> editList(source, MaintenanceList.ALLOW, args);
            case "staff" -> {
                if (source.hasPermission("betterpvp.maintenance.staff")) {
                    editList(source, MaintenanceList.STAFF, args);
                } else {
                    source.sendMessage(Component.translatable("proxy.maintenance.no-permission"));
                }
            }
            default -> source.sendMessage(Component.translatable("proxy.maintenance.usage"));
        }
    }

    private void editList(CommandSource source, MaintenanceList list, String[] args) {
        if (args.length != 3 || !(args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("remove"))) {
            source.sendMessage(Component.translatable("proxy.maintenance.usage"));
            return;
        }
        final String name = args[2];
        if (!MaintenanceState.isValidName(name)) {
            source.sendMessage(Component.translatable("proxy.maintenance.invalid-name", Component.text(name)));
            return;
        }
        final boolean add = args[1].equalsIgnoreCase("add");
        final String done = "proxy.maintenance." + list.key() + (add ? ".added" : ".removed");
        change(source, () -> {
            if (add) {
                store.add(list, name);
            } else {
                store.remove(list, name);
            }
        }, Component.translatable(done, Component.text(name)));
    }

    /** Writes off the command thread, since the store waits on NATS. */
    private void change(CommandSource source, Write write, Component done) {
        proxy.getScheduler().buildTask(plugin, () -> {
            try {
                write.run();
                source.sendMessage(done);
            } catch (IOException exception) {
                logger.warn("Could not change maintenance", exception);
                source.sendMessage(Component.translatable("proxy.maintenance.failed"));
            }
        }).schedule();
    }

    private boolean isStaff(CommandSource source) {
        return source.hasPermission("betterpvp.maintenance")
                || (source instanceof Player player && state.contains(MaintenanceList.STAFF, player.getUsername()));
    }

    private Component status() {
        return Component.translatable(state.isEnabled() ? "proxy.maintenance.status.on" : "proxy.maintenance.status.off",
                names(MaintenanceList.STAFF), names(MaintenanceList.ALLOW));
    }

    private Component names(MaintenanceList list) {
        final List<String> names = state.names(list);
        return names.isEmpty()
                ? Component.translatable("proxy.maintenance.nobody")
                : Component.text(String.join(", ", names));
    }

    @Override
    public List<String> suggest(Invocation invocation) {
        final String[] args = invocation.arguments();
        final Stream<String> options = switch (args.length) {
            case 0, 1 -> Stream.of("status", "on", "off", "allow", "staff");
            case 2 -> args[0].equalsIgnoreCase("allow") || args[0].equalsIgnoreCase("staff")
                    ? Stream.of("add", "remove") : Stream.empty();
            case 3 -> suggestNames(args[0], args[1]);
            default -> Stream.empty();
        };
        final String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }

    private Stream<String> suggestNames(String listName, String action) {
        final MaintenanceList list = Arrays.stream(MaintenanceList.values())
                .filter(candidate -> candidate.key().equalsIgnoreCase(listName))
                .findFirst()
                .orElse(null);
        if (list == null) {
            return Stream.empty();
        }
        if (action.equalsIgnoreCase("remove")) {
            return state.names(list).stream();
        }
        return proxy.getAllPlayers().stream().map(Player::getUsername);
    }

    @FunctionalInterface
    private interface Write {
        void run() throws IOException;
    }
}
