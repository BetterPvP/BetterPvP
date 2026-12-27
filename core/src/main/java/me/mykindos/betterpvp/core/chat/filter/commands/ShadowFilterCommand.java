package me.mykindos.betterpvp.core.chat.filter.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Set;
import me.mykindos.betterpvp.core.chat.filter.ShadowChatFilterManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

/**
 * {@code /shadowfilter} manages the shadow filter's words: {@code add}, {@code remove}, {@code list} and
 * {@code reload}.
 */
@Singleton
public class ShadowFilterCommand extends BrigadierCommand {

    @Inject
    public ShadowFilterCommand(ClientManager clientManager) {
        super(clientManager, "shadowfilter", "core.command.shadow-filter.description");
        anySender(input -> UtilMessage.message(input.sender(), ChatFilterCommand.PREFIX, "core.command.shadowfilter.usage"));
    }

    @Singleton
    @BrigadierSubCommand(ShadowFilterCommand.class)
    public static class ShadowFilterAddCommand extends BrigadierCommand {

        private final CommandArgument<String> word = CommandArgument.of("word", StringArgumentType::greedyString);

        private final ShadowChatFilterManager filterManager;

        @Inject
        public ShadowFilterAddCommand(ClientManager clientManager, ShadowChatFilterManager filterManager) {
            super(clientManager, "add", "core.command.shadow-filter-add.description");
            this.filterManager = filterManager;
            playerOnly(this::run, word);
        }

        private void run(PlayerInput input) {
            final CommandSender sender = input.sender();
            final String word = input.get(this.word).toLowerCase();
            filterManager.addFilteredWord(word, input.client()).thenAccept(success ->
                    UtilMessage.message(sender, ChatFilterCommand.PREFIX,
                            success ? "core.command.shadowfilter.add.success" : "core.command.shadowfilter.add.exists",
                            Component.text(word)));
        }
    }

    @Singleton
    @BrigadierSubCommand(ShadowFilterCommand.class)
    public static class ShadowFilterRemoveCommand extends BrigadierCommand {

        private final CommandArgument<String> word;

        private final ShadowChatFilterManager filterManager;

        @Inject
        public ShadowFilterRemoveCommand(ClientManager clientManager, ShadowChatFilterManager filterManager) {
            super(clientManager, "remove", "core.command.shadow-filter-remove.description");
            this.filterManager = filterManager;
            this.word = CommandArgument.of("word", StringArgumentType::greedyString)
                    .suggests(source -> filterManager.getFilteredWords().stream());
            anySender(this::run, word);
        }

        private void run(CommandInput input) {
            final CommandSender sender = input.sender();
            final String word = input.get(this.word).toLowerCase();
            filterManager.removeFilteredWord(word).thenAccept(success -> UtilMessage.message(sender, ChatFilterCommand.PREFIX,
                    success ? "core.command.shadowfilter.remove.success" : "core.command.shadowfilter.remove.not_found",
                    Component.text(word)));
        }
    }

    @Singleton
    @BrigadierSubCommand(ShadowFilterCommand.class)
    public static class ShadowFilterListCommand extends BrigadierCommand {

        private final ShadowChatFilterManager filterManager;

        @Inject
        public ShadowFilterListCommand(ClientManager clientManager, ShadowChatFilterManager filterManager) {
            super(clientManager, "list", "core.command.shadow-filter-list.description");
            this.filterManager = filterManager;
            anySender(this::run);
        }

        private void run(CommandInput input) {
            final CommandSender sender = input.sender();
            final Set<String> filteredWords = filterManager.getFilteredWords();
            if (filteredWords.isEmpty()) {
                UtilMessage.message(sender, ChatFilterCommand.PREFIX, "core.command.shadowfilter.list.empty");
                return;
            }
            UtilMessage.message(sender, ChatFilterCommand.PREFIX,
                    ChatFilterCommand.wordList("core.command.shadowfilter.list.header", filteredWords));
        }
    }

    @Singleton
    @BrigadierSubCommand(ShadowFilterCommand.class)
    public static class ShadowFilterReloadCommand extends BrigadierCommand {

        private final ShadowChatFilterManager filterManager;

        @Inject
        public ShadowFilterReloadCommand(ClientManager clientManager, ShadowChatFilterManager filterManager) {
            super(clientManager, "reload", "core.command.shadow-filter-reload.description");
            this.filterManager = filterManager;
            anySender(this::run);
        }

        private void run(CommandInput input) {
            filterManager.loadFilteredWords();
            UtilMessage.message(input.sender(), ChatFilterCommand.PREFIX, "core.command.shadowfilter.reload.done");
        }
    }
}
