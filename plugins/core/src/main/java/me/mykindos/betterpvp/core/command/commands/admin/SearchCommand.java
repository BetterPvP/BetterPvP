package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDController;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemEventRepository;
import me.mykindos.betterpvp.core.logging.menu.CachedLogMenu;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Singleton
public class SearchCommand extends Command {

    @Inject
    SearchCommand(SearchItemSubCommand item, SearchPlayerSubCommand player, SearchOnlineSubCommand online) {
        subCommands.addAll(List.of(item, player, online));
    }

    @Override
    public String getName() {
        return "search";
    }

    @Override
    public String getDescription() {
        return "core.command.search.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        UtilMessage.message(player, "core.prefix.search", "core.command.search.usage");
    }

    @Singleton
    public static class SearchItemSubCommand extends Command {

        /** Shorter parts would match most items. */
        static final int MIN_LENGTH = 4;
        /** At most this many matches are listed. */
        static final int MAX_MATCHES = 10;
        private static final Pattern ID_PART = Pattern.compile("[0-9a-fA-F-]+");

        private final ItemEventRepository itemEvents;
        private final LogRepository logRepository;

        @Inject
        SearchItemSubCommand(ItemEventRepository itemEvents, LogRepository logRepository) {
            this.itemEvents = itemEvents;
            this.logRepository = logRepository;
        }

        @Override
        public String getName() {
            return "item";
        }

        @Override
        public String getDescription() {
            return "core.command.search-item.description";
        }

        public Component getUsage() {
            return Translations.component("core.command.search.item.usage");
        }

        /**
         * Finds the items in the item trail whose id contains what was typed. One match opens its history, several
         * are listed to pick from. The id is not completed as it is typed, which would read the trail on every key.
         */
        @Override
        public void execute(Player player, Client client, String... args) {
            if (args.length < 1) {
                UtilMessage.message(player, "core.prefix.search", getUsage());
                return;
            }

            final String part = args[0];
            if (part.length() < MIN_LENGTH) {
                UtilMessage.message(player, "core.prefix.search", "core.command.search.item.too_short",
                        Component.text(MIN_LENGTH));
                return;
            }
            if (!ID_PART.matcher(part).matches()) {
                UtilMessage.message(player, "core.prefix.search", "core.command.search.item.invalid_id",
                        Component.text(part));
                return;
            }

            final Core plugin = JavaPlugin.getPlugin(Core.class);
            UtilServer.runTaskAsync(plugin, () -> {
                final List<ItemEventRepository.ItemMatch> matches = itemEvents.findItems(part, MAX_MATCHES + 1);
                UtilServer.runTask(plugin, () -> {
                    if (player.isOnline()) {
                        show(player, part, matches);
                    }
                });
            });
        }

        private void show(Player player, String part, List<ItemEventRepository.ItemMatch> matches) {
            if (matches.isEmpty()) {
                UtilMessage.message(player, "core.prefix.search", "core.command.search.item.not_found",
                        Component.text(part));
                return;
            }

            if (matches.size() == 1) {
                final ItemEventRepository.ItemMatch match = matches.getFirst();
                final String title = Objects.requireNonNullElse(match.name(), match.id());
                new CachedLogMenu(title, LogContext.ITEM, match.id(), ItemAction.PREFIX, CachedLogMenu.ITEM,
                        JavaPlugin.getPlugin(Core.class), logRepository, null).show(player);
                return;
            }

            final boolean more = matches.size() > MAX_MATCHES;
            Component list = more
                    ? Translations.component("core.command.search.item.too_many", Component.text(MAX_MATCHES))
                    : Translations.component("core.command.search.item.several", Component.text(matches.size()));
            for (ItemEventRepository.ItemMatch match : matches.subList(0, Math.min(matches.size(), MAX_MATCHES))) {
                list = list.appendNewline().append(Translations.component("core.command.search.item.match",
                                Component.text(Objects.requireNonNullElse(match.name(), "?"), NamedTextColor.GREEN),
                                Component.text(match.id(), NamedTextColor.LIGHT_PURPLE))
                        .clickEvent(ClickEvent.runCommand("/search item " + match.id()))
                        .hoverEvent(HoverEvent.showText(Translations.component("core.item.uuid.search_by_uuid",
                                Translations.component("core.item.uuid.click").color(NamedTextColor.WHITE)))));
            }
            UtilMessage.message(player, "core.prefix.search", list);
        }

        @Override
        public String getArgumentType(int argCount) {
            return ArgumentType.NONE.name();
        }
    }

    @Singleton
    public static class SearchPlayerSubCommand extends Command {

        private final ClientManager clientManager;
        private final LogRepository logRepository;

        @Inject
        SearchPlayerSubCommand(ClientManager clientManager, LogRepository logRepository) {
            this.clientManager = clientManager;
            this.logRepository = logRepository;
        }

        @Override
        public String getName() {
            return "player";
        }

        @Override
        public String getDescription() {
        return "core.command.search-player.description";
    }

        public Component getUsage() {
            return Translations.component("core.command.search.player.usage");
        }

        @Override
        public void execute(Player player, Client client, String... args) {
            if (args.length < 1) {
                UtilMessage.message(player, "core.prefix.search", getUsage());
                return;
            }

            UtilServer.runTaskAsync(JavaPlugin.getPlugin(Core.class), () -> {
                clientManager.search().offline(args[0]).thenAcceptAsync(clientOptional -> {
                    if (clientOptional.isEmpty()) {
                        UtilMessage.message(player, "core.prefix.search", "core.command.search.player.invalid_player", Component.text(args[0]));
                        return;
                    }

                    Client targetClient = clientOptional.get();
                    CachedLogMenu cachedLogMenu = new CachedLogMenu(targetClient.getName(), LogContext.CLIENT, targetClient.getUniqueId().toString(), ItemAction.PREFIX, CachedLogMenu.ITEM, JavaPlugin.getPlugin(Core.class), logRepository, null);
                    UtilServer.runTask(JavaPlugin.getPlugin(Core.class), () -> {
                        cachedLogMenu.show(player);
                    });
                });
            });
        }

        @Override
        public String getArgumentType(int argCount) {
            if (argCount == 1) {
                return ArgumentType.PLAYER.name();
            }
            return ArgumentType.NONE.name();
        }
    }

    @Singleton
    public static class SearchOnlineSubCommand extends Command {

        private final ClientManager clientManager;
        private final UUIDController uuidController;

        @Inject
        SearchOnlineSubCommand(ClientManager clientManager, UUIDController uuidController) {
            this.clientManager = clientManager;
            this.uuidController = uuidController;
        }

        @Override
        public String getName() {
            return "online";
        }

        @Override
        public String getDescription() {
        return "core.command.search-online.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            clientManager.sendMessageToRank("core.prefix.search", Translations.component("core.command.search.online.retrieving",
                    Component.text(player.getName())), Rank.TRIAL_MOD);

            boolean atLeastOneUUIDItemFound = false;
            for (Player online : Bukkit.getOnlinePlayers()) {
                boolean hasAtLeastOneUUIDItem = false;
                Component component = Translations.component("core.command.search.online.holding", Component.text(online.getName()));
                for (UUIDController.UUIDEntry entry : uuidController.getUUIDItems(online)) {
                    final UUIDItem uuidItem = entry.getUuidItem();
                    if (!hasAtLeastOneUUIDItem) {
                        hasAtLeastOneUUIDItem = true;
                    }
                    component = component.appendNewline().append(Translations.component("core.command.search.online.entry",
                            Component.text(uuidItem.getIdentifier()),
                            Component.text(uuidItem.getUuid().toString())));
                }
                if (hasAtLeastOneUUIDItem) {
                    atLeastOneUUIDItemFound = true;
                    UtilMessage.message(player, "core.prefix.search", component);
                }

            }
            if (!atLeastOneUUIDItemFound) {
                //there are no UUIDItems being held
                UtilMessage.message(player, "core.prefix.search", "core.command.search.online.none");
            }
        }

        @Override
        public String getArgumentType(int argCount) {
            return ArgumentType.NONE.name();
        }
    }
}