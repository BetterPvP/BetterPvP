package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.offlinemessages.commands.OfflineMessagesCommand;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.arguments.ArgumentException;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static me.mykindos.betterpvp.core.command.brigadier.CommandFixtures.config;
import static me.mykindos.betterpvp.core.command.brigadier.CommandFixtures.dispatcher;
import static me.mykindos.betterpvp.core.command.brigadier.CommandFixtures.plain;
import static me.mykindos.betterpvp.core.command.brigadier.CommandFixtures.rootWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@DisplayName("Command forms")
class CommandFormsTest {

    private final CommandFixtures fixtures = new CommandFixtures();
    private EnglishCommandMessages messages;

    @BeforeEach
    void openMessages() {
        messages = EnglishCommandMessages.open();
    }

    @AfterEach
    void closeMessages() {
        messages.close();
    }

    /**
     * {@code /pay <target>}, {@code /pay <target> <amount> <note>} and, for operators, {@code /pay <everyone>}.
     */
    private static final class PayCommand extends BrigadierCommand {
        private final CommandArgument<String> target = CommandArgument.of("target", StringArgumentType::word)
                .requires(source -> !source.getSender().isOp());
        private final CommandArgument<Integer> amount = CommandArgument.of("amount", () -> IntegerArgumentType.integer(1));
        private final CommandArgument<String> note = CommandArgument.of("note", StringArgumentType::greedyString);
        private final CommandArgument<String> everyone = CommandArgument.of("everyone", StringArgumentType::word)
                .requires(source -> source.getSender().isOp());
        private final List<String> runs = new ArrayList<>();

        private PayCommand(ClientManager clientManager) {
            super(clientManager, "pay", "core.command.set-protection.description");
            anySender(input -> runs.add("anyone to " + input.get(target)), target);
            playerOnly(input -> runs.add(input.client().getName() + " " + (input.get(amount) + 1) + " to " + input.get(target)
                    + ": " + input.get(note)), target, amount, note);
            anySender(input -> runs.add("everyone " + input.get(everyone)), everyone);
        }
    }

    private PayCommand pay() {
        final PayCommand command = new PayCommand(fixtures.clientManager);
        command.setConfig(config("pay.requiredRank=PLAYER"));
        return command;
    }

    private static String sent(CommandSender sender) {
        final ArgumentCaptor<Component> message = ArgumentCaptor.forClass(Component.class);
        verify(sender).sendMessage(message.capture());
        return plain(message.getValue());
    }

    @Test
    @DisplayName("forms that start the same share a tree, and each gets its typed values")
    void formsShareATree() throws CommandSyntaxException {
        final PayCommand command = pay();
        final CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(command);
        final CommandSourceStack alice = fixtures.source(fixtures.player("Alice", Rank.PLAYER, false));

        dispatcher.execute("pay Bob", alice);
        dispatcher.execute("pay Bob 5 for the sword", alice);

        assertEquals(List.of("anyone to Bob", "Alice 6 to Bob: for the sword"), command.runs);
    }

    @Test
    @DisplayName("leaving out an argument at any point shows the forms the sender can use")
    void missingArgumentShowsUsage() throws CommandSyntaxException {
        final PayCommand command = pay();
        final CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(command);
        final Player alice = fixtures.player("Alice", Rank.PLAYER, false);
        final Player carol = fixtures.player("Carol", Rank.PLAYER, false);

        dispatcher.execute("pay", fixtures.source(alice));
        dispatcher.execute("pay Bob 5", fixtures.source(carol));

        final String usage = "Usage: /pay <target>\n/pay <target> <amount> <note>";
        assertTrue(sent(alice).endsWith(usage));
        assertTrue(sent(carol).endsWith(usage));
        assertTrue(command.runs.isEmpty());
    }

    @Test
    @DisplayName("an argument's requirement decides which form runs")
    void requirementPicksTheForm() throws CommandSyntaxException {
        final PayCommand command = pay();
        final CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(command);
        final Player op = fixtures.player("Op", Rank.PLAYER, true);

        dispatcher.execute("pay Bob", fixtures.source(op));
        dispatcher.execute("pay", fixtures.source(op));

        assertEquals(List.of("everyone Bob"), command.runs);
        assertTrue(sent(op).endsWith("Usage: /pay <everyone>"));
    }

    @Test
    @DisplayName("the console can run anySender forms but not playerOnly forms")
    void consoleRunsOnlyAnySender() throws CommandSyntaxException {
        final PayCommand command = pay();
        final CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(command);
        final CommandSourceStack console = fixtures.source(fixtures.console());

        dispatcher.execute("pay Bob", console);
        final CommandSyntaxException refused = assertThrows(CommandSyntaxException.class,
                () -> dispatcher.execute("pay Bob 5 hi", console));

        assertSame(ArgumentException.PLAYER_ONLY, refused.getType());
        assertEquals(List.of("anyone to Bob"), command.runs);
    }

    @Test
    @DisplayName("the usages in /help leave out incomplete forms")
    void helpUsagesLeaveOutIncompleteForms() {
        final PayCommand command = new PayCommand(fixtures.clientManager);
        final BrigadierCommand root = rootWith(fixtures.clientManager,
                config("root.requiredRank=PLAYER", "root.pay.requiredRank=PLAYER"), command);
        final CommandSourceStack alice = fixtures.source(fixtures.player("Alice", Rank.PLAYER, false));

        assertEquals("root pay <target>\nroot pay <target> <amount> <note>", command.getUsages(alice, "root"));
        assertEquals("root\nroot pay <target>\nroot pay <target> <amount> <note>", root.getUsages(alice, null));
    }

    @Test
    @DisplayName("a repeated form and a reused argument name are refused, as Brigadier would silently merge them")
    void ambiguousFormsAreRefused() {
        final CommandArgument<String> name = CommandArgument.of("name", StringArgumentType::word);
        final CommandArgument<Integer> sameName = CommandArgument.of("name", IntegerArgumentType::integer);

        assertThrows(IllegalArgumentException.class, () -> new FormsCommand(fixtures.clientManager, name, name));
        assertThrows(IllegalArgumentException.class, () -> new FormsCommand(fixtures.clientManager, name, sameName));
    }

    @Test
    @DisplayName("two arguments with one name in a form, and one word with two requirements, are refused")
    void ambiguousPartsAreRefused() {
        final CommandArgument<String> name = CommandArgument.of("name", StringArgumentType::word);

        assertThrows(IllegalArgumentException.class, () -> new CommandForms().add(List.of(name, name), context -> 1));
        assertThrows(IllegalArgumentException.class, () -> new FormsCommand(fixtures.clientManager,
                CommandLiteral.of("reload"), CommandLiteral.of("reload").requires(source -> false)));
    }

    /**
     * {@code /warp list}, {@code /warp go <place> <spot>} and, for operators, {@code /warp set <place>}.
     */
    private static final class WarpCommand extends BrigadierCommand {
        private final CommandArgument<String> place = CommandArgument.of("place", StringArgumentType::word)
                .suggests(source -> Stream.of("spawn", "shops"));
        private final CommandArgument<String> spot = CommandArgument.of("spot", StringArgumentType::word)
                .suggestsWith((context, builder) -> builder
                        .suggest(context.getArgument("place", String.class) + "-door").buildFuture());
        private final CommandArgument<Integer> newPlace = CommandArgument.of("place", IntegerArgumentType::integer);
        private final List<String> runs = new ArrayList<>();

        private WarpCommand(ClientManager clientManager) {
            super(clientManager, "warp", "core.command.set-protection.description");
            anySender(input -> runs.add("list"), literal("list"));
            anySender(input -> runs.add("list all"), literal("list"), literal("all"));
            anySender(input -> runs.add("go " + input.get(place) + " " + input.get(spot)), literal("go"), place, spot);
            anySender(input -> runs.add("set " + (input.get(newPlace) + 1)),
                    literal("set").requires(source -> source.getSender().isOp()), newPlace);
        }
    }

    private WarpCommand warp() {
        final WarpCommand command = new WarpCommand(fixtures.clientManager);
        command.setConfig(config("warp.requiredRank=PLAYER"));
        return command;
    }

    private static List<String> suggestions(CommandDispatcher<CommandSourceStack> dispatcher, String input, CommandSourceStack source) {
        return dispatcher.getCompletionSuggestions(dispatcher.parse(input, source))
                .join().getList().stream().map(Suggestion::getText).toList();
    }

    @Test
    @DisplayName("literals branch the tree, and branches can reuse an argument name for another type")
    void literalsBranchTheTree() throws CommandSyntaxException {
        final WarpCommand command = warp();
        final CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(command);
        final CommandSourceStack op = fixtures.source(fixtures.player("Op", Rank.PLAYER, true));

        dispatcher.execute("warp list", op);
        dispatcher.execute("warp list all", op);
        dispatcher.execute("warp go spawn door", op);
        dispatcher.execute("warp set 4", op);

        assertEquals(List.of("list", "list all", "go spawn door", "set 5"), command.runs);
    }

    @Test
    @DisplayName("a literal's requirement hides its branch and its usage")
    void literalRequirement() throws CommandSyntaxException {
        final WarpCommand command = warp();
        final CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(command);
        final Player alice = fixtures.player("Alice", Rank.PLAYER, false);
        final CommandSourceStack source = fixtures.source(alice);

        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("warp set 4", source));
        assertFalse(dispatcher.getRoot().getChild("warp").getChild("set").canUse(source));
        dispatcher.execute("warp go", source);

        assertTrue(sent(alice).endsWith("Usage: /warp list\n/warp list all\n/warp go <place> <spot>"));
        assertTrue(command.runs.isEmpty());
    }

    @Test
    @DisplayName("suggestsWith can read an earlier argument")
    void suggestsWithReadsEarlierArgument() {
        final CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(warp());
        final CommandSourceStack source = fixtures.source(fixtures.player("Alice", Rank.PLAYER, false));

        assertEquals(List.of("shops"), suggestions(dispatcher, "warp go sh", source));
        assertEquals(List.of("spawn-door"), suggestions(dispatcher, "warp go spawn ", source));
    }

    private static final class FormsCommand extends BrigadierCommand {
        private FormsCommand(ClientManager clientManager, CommandPart... oneFormEach) {
            super(clientManager, "forms", "core.command.set-protection.description");
            for (CommandPart part : oneFormEach) {
                anySender(input -> { }, part);
            }
        }
    }

    @Test
    @DisplayName("/offlinemessages converts the period and suggests units")
    void offlineMessages() throws CommandSyntaxException {
        final OfflineMessagesHandler handler = mock(OfflineMessagesHandler.class);
        final OfflineMessagesCommand command = new OfflineMessagesCommand(fixtures.clientManager, handler);
        command.setConfig(config("offlinemessages.requiredRank=PLAYER"));
        final CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(command);
        final Player alice = fixtures.player("Alice", Rank.PLAYER, false);
        final CommandSourceStack source = fixtures.source(alice);
        final Client client = fixtures.clientManager.search().online(alice);

        dispatcher.execute("offlinemessages 2 h", source);
        dispatcher.execute("offlinemessages 3 minutes", source);

        verify(handler).showMenuForMessagesForClientAfterTime(alice, client, 2 * 60 * 60 * 1000L);
        verify(handler).showMenuForMessagesForClientAfterTime(alice, client, 3 * 60 * 1000L);
        assertEquals(List.of("minutes"), dispatcher.getCompletionSuggestions(dispatcher.parse("offlinemessages 3 M", source))
                .join().getList().stream().map(Suggestion::getText).toList());
        assertEquals("Retrieve your offline messages from a given time period", command.getDescription());
    }
}
