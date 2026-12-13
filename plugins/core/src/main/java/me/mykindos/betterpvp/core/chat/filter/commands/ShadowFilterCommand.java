package me.mykindos.betterpvp.core.chat.filter.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.chat.filter.ShadowChatFilterManager;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Singleton
public class ShadowFilterCommand extends Command {

    private final ShadowChatFilterManager filterManager;

    @Inject
    ShadowFilterCommand(ShadowChatFilterManager filterManager, ShadowFilterAddCommand add,
            ShadowFilterRemoveCommand remove, ShadowFilterListCommand list, ShadowFilterReloadCommand reload) {
        this.filterManager = filterManager;
        subCommands.addAll(List.of(add, remove, list, reload));
    }

    @Override
    public String getName() {
        return "shadowfilter";
    }

    @Override
    public String getDescription() {
        return "core.command.shadow-filter.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.usage");
    }

    @Override
    public Rank getRequiredRank() {
        return Rank.ADMIN;
    }


    @Singleton
    public static class ShadowFilterAddCommand extends Command {
        private final ShadowChatFilterManager filterManager;

        @Inject
        ShadowFilterAddCommand(ShadowChatFilterManager filterManager) {
            this.filterManager = filterManager;
        }

        @Override
        public String getName() {
            return "add";
        }

        @Override
        public String getDescription() {
        return "core.command.shadow-filter-add.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            if (args.length < 1) {
                UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.add.usage");
                return;
            }

            String word = String.join(" ", args).toLowerCase();

            filterManager.addFilteredWord(word, client).thenAccept(success -> {
                if (success) {
                    UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.add.success", Component.text(word));
                } else {
                    UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.add.exists", Component.text(word));
                }
            });
        }
    }

    @Singleton
    public static class ShadowFilterRemoveCommand extends Command {
        private final ShadowChatFilterManager filterManager;

        @Inject
        ShadowFilterRemoveCommand(ShadowChatFilterManager filterManager) {
            this.filterManager = filterManager;
        }

        @Override
        public String getName() {
            return "remove";
        }

        @Override
        public String getDescription() {
        return "core.command.shadow-filter-remove.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            if (args.length < 1) {
                UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.remove.usage");
                return;
            }

            String word = args[0].toLowerCase();

            filterManager.removeFilteredWord(word).thenAccept(success -> {
                if (success) {
                    UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.remove.success", Component.text(word));
                } else {
                    UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.remove.not_found", Component.text(word));
                }
            });
        }
    }

    @Singleton
    public static class ShadowFilterListCommand extends Command {
        private final ShadowChatFilterManager filterManager;

        @Inject
        ShadowFilterListCommand(ShadowChatFilterManager filterManager) {
            this.filterManager = filterManager;
        }

        @Override
        public String getName() {
            return "list";
        }

        @Override
        public String getDescription() {
        return "core.command.shadow-filter-list.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            Set<String> filteredWords = filterManager.getFilteredWords();

            if (filteredWords.isEmpty()) {
                UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.list.empty");
                return;
            }

            Component message = Translations.component("core.command.shadowfilter.list.header").color(NamedTextColor.GREEN);
            List<String> sortedWords = new ArrayList<>(filteredWords);
            sortedWords.sort(String::compareTo);

            for (String word : sortedWords) {
                message = message.appendNewline().append(Component.text("- ", NamedTextColor.GRAY))
                        .append(Component.text(word, NamedTextColor.YELLOW));
            }

            UtilMessage.message(player, "core.prefix.command", message);
        }
    }

    @Singleton
    public static class ShadowFilterReloadCommand extends Command {
        private final ShadowChatFilterManager filterManager;

        @Inject
        ShadowFilterReloadCommand(ShadowChatFilterManager filterManager) {
            this.filterManager = filterManager;
        }

        @Override
        public String getName() {
            return "reload";
        }

        @Override
        public String getDescription() {
        return "core.command.shadow-filter-reload.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            filterManager.loadFilteredWords();
            UtilMessage.message(player, "core.prefix.command", "core.command.shadowfilter.reload.done");
        }
    }
}
