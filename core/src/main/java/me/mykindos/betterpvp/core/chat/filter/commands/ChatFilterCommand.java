package me.mykindos.betterpvp.core.chat.filter.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Set;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.chat.filter.impl.DatabaseFilterService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

/**
 * {@code /chatfilter} manages the words the general chat filter blocks: {@code add}, {@code remove}, {@code list} and
 * {@code reload}.
 */
@Singleton
public class ChatFilterCommand extends BrigadierCommand {

    static final String PREFIX = "core.prefix.command";

    @Inject
    public ChatFilterCommand(ClientManager clientManager) {
        super(clientManager, "chatfilter", "core.command.chat-filter.description");
        anySender(input -> UtilMessage.message(input.sender(), PREFIX, "core.command.chatfilter.usage"));
    }

    /**
     * Lists filtered words under a header, one per line in alphabetical order.
     */
    static Component wordList(String headerKey, Set<String> words) {
        Component message = Translations.component(headerKey).color(NamedTextColor.GREEN);
        for (String word : words.stream().sorted().toList()) {
            message = message.appendNewline().append(Component.text("- ", NamedTextColor.GRAY))
                    .append(Component.text(word, NamedTextColor.YELLOW));
        }
        return message;
    }

    @Singleton
    @BrigadierSubCommand(ChatFilterCommand.class)
    public static class ChatFilterAddCommand extends BrigadierCommand {

        private final CommandArgument<String> word = CommandArgument.of("word", StringArgumentType::greedyString);

        private final IFilterService filterService;

        @Inject
        public ChatFilterAddCommand(ClientManager clientManager, IFilterService filterService) {
            super(clientManager, "add", "core.command.chat-filter-add.description");
            this.filterService = filterService;
            anySender(this::run, word);
        }

        private void run(CommandInput input) {
            final CommandSender sender = input.sender();
            final String word = input.get(this.word).toLowerCase();
            filterService.addFilteredWord(word).thenAccept(success -> UtilMessage.message(sender, PREFIX,
                    success ? "core.command.chatfilter.add.success" : "core.command.chatfilter.add.exists",
                    Component.text(word, NamedTextColor.YELLOW)));
        }
    }

    @Singleton
    @BrigadierSubCommand(ChatFilterCommand.class)
    public static class ChatFilterRemoveCommand extends BrigadierCommand {

        private final CommandArgument<String> word;

        private final IFilterService filterService;

        @Inject
        public ChatFilterRemoveCommand(ClientManager clientManager, IFilterService filterService) {
            super(clientManager, "remove", "core.command.chat-filter-remove.description");
            this.filterService = filterService;
            this.word = CommandArgument.of("word", StringArgumentType::greedyString)
                    .suggests(source -> filterService.getFilteredWords().stream());
            anySender(this::run, word);
        }

        private void run(CommandInput input) {
            final CommandSender sender = input.sender();
            final String word = input.get(this.word).toLowerCase();
            filterService.removeFilteredWord(word).thenAccept(success -> UtilMessage.message(sender, PREFIX,
                    success ? "core.command.chatfilter.remove.success" : "core.command.chatfilter.remove.notfound",
                    Component.text(word, NamedTextColor.YELLOW)));
        }
    }

    @Singleton
    @BrigadierSubCommand(ChatFilterCommand.class)
    public static class ChatFilterListCommand extends BrigadierCommand {

        private final IFilterService filterService;

        @Inject
        public ChatFilterListCommand(ClientManager clientManager, IFilterService filterService) {
            super(clientManager, "list", "core.command.chat-filter-list.description");
            this.filterService = filterService;
            anySender(this::run);
        }

        private void run(CommandInput input) {
            final CommandSender sender = input.sender();
            final Set<String> filteredWords = filterService.getFilteredWords();
            if (filteredWords.isEmpty()) {
                UtilMessage.message(sender, PREFIX, "core.command.chatfilter.list.empty");
                return;
            }
            UtilMessage.message(sender, PREFIX, wordList("core.command.chatfilter.list.header", filteredWords));
        }
    }

    @Singleton
    @BrigadierSubCommand(ChatFilterCommand.class)
    public static class ChatFilterReloadCommand extends BrigadierCommand {

        private final IFilterService filterService;

        @Inject
        public ChatFilterReloadCommand(ClientManager clientManager, IFilterService filterService) {
            super(clientManager, "reload", "core.command.chat-filter-reload.description");
            this.filterService = filterService;
            anySender(this::run);
        }

        private void run(CommandInput input) {
            if (filterService instanceof DatabaseFilterService databaseFilterService) {
                databaseFilterService.loadFilteredWords();
                UtilMessage.message(input.sender(), PREFIX, "core.command.chatfilter.reload.done");
            }
        }
    }
}
