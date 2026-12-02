package me.mykindos.betterpvp.core.quest.conversation;

import com.fasterxml.jackson.databind.ObjectMapper;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.content.ContentRecord;
import me.mykindos.betterpvp.core.content.ContentRepository;
import me.mykindos.betterpvp.core.content.ContentType;
import me.mykindos.betterpvp.core.quest.conversation.event.ConversationEndEvent;
import me.mykindos.betterpvp.core.quest.conversation.event.ConversationNodeEnterEvent;
import me.mykindos.betterpvp.core.quest.conversation.event.ConversationResponseEvent;
import me.mykindos.betterpvp.core.quest.model.PrimitiveData;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.quest.primitive.TestQuestHandlers;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Conversations walk a player through lines and responses")
class ConversationManagerTest {

    private ServerMock server;
    private PlayerMock player;
    private Gamer gamer;
    private ContentRepository content;
    private ConversationRegistry registry;
    private QuestPrimitiveHandlers handlers;
    private ConversationManager manager;
    private final List<String> ran = new ArrayList<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        gamer = mock(Gamer.class, RETURNS_DEEP_STUBS);
        when(gamer.getPlayer()).thenReturn(player);
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clients.search().online(player).getGamer()).thenReturn(gamer);
        content = mock(ContentRepository.class);
        registry = new ConversationRegistry(content);
        handlers = TestQuestHandlers.create();
        handlers.registerAction("test.record", (who, data) -> ran.add(data.getString("tag")));
        manager = new ConversationManager(clients, registry, handlers);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("starting freezes the player, pins their hotbar and enters the first line")
    void startingFreezesAndEnters() {
        assertTrue(manager.start(player, twoLines()));

        assertTrue(manager.inConversation(player));
        assertEquals(5, player.getInventory().getHeldItemSlot());
        assertFrozen(true);
        server.getPluginManager().assertEventFired(ConversationNodeEnterEvent.class,
                event -> event.getNodeId().equals("hello"));
        verify(gamer).setOffhandExecutor(eq(100), any());
    }

    @Test
    @DisplayName("confirming takes the selected response, runs its actions and follows it")
    void confirmingFollowsTheResponse() {
        final List<String> thens = new ArrayList<>();
        manager.start(player, Conversations.builder("talk").typewriterCps(0)
                .node("hello", node -> node.speaker("Guard").body("Halt!")
                        .response(r -> r.id("ask").label("Why?").goTo("why").then(p -> thens.add("ask")))
                        .response(r -> r.id("leave").label("Bye").end()))
                .node("why", node -> node.body("Orders."))
                .build());

        manager.confirm(player);

        assertEquals(List.of("ask"), thens);
        server.getPluginManager().assertEventFired(ConversationResponseEvent.class,
                event -> event.getNodeId().equals("hello") && event.getResponseId().equals("ask"));
        server.getPluginManager().assertEventFired(ConversationNodeEnterEvent.class,
                event -> event.getNodeId().equals("why"));
        assertTrue(manager.inConversation(player));
    }

    @Test
    @DisplayName("confirming a line with no responses closes the conversation as completed")
    void confirmingTheLastLineCompletes() {
        final CompletableFuture<Boolean> done = gated("talk", twoLines());

        manager.select(player, 1);
        manager.confirm(player);
        manager.confirm(player);

        assertTrue(done.join());
        assertFalse(manager.inConversation(player));
        assertFrozen(false);
        server.getPluginManager().assertEventFired(ConversationEndEvent.class, ConversationEndEvent::isCompleted);
    }

    @Test
    @DisplayName("ending early aborts the conversation, and the gate resolves false")
    void endingEarlyAborts() {
        final CompletableFuture<Boolean> done = gated("talk", twoLines());

        manager.end(player);
        manager.end(player);

        assertFalse(done.join());
        server.getPluginManager().assertEventFired(ConversationEndEvent.class, event -> !event.isCompleted());
    }

    @Test
    @DisplayName("scrolling wraps around the responses, and number keys jump to one in range")
    void scrollingWrapsAndKeysJump() {
        manager.start(player, threeChoices(r -> { }));

        manager.scroll(player, -1);
        manager.confirm(player);
        assertEquals(List.of("third"), ran);

        manager.start(player, threeChoices(r -> { }));
        manager.select(player, 7);
        manager.scroll(player, 4);
        manager.confirm(player);
        assertEquals(List.of("third", "second"), ran);
    }

    @Test
    @DisplayName("responses whose conditions fail are neither shown nor selectable")
    void failingConditionsHideResponses() {
        handlers.registerCondition("test.never", (who, data) -> false);
        manager.start(player, threeChoices(r -> {
            final PrimitiveData never = new PrimitiveData();
            never.setType("test.never");
            r.getConditions().add(never);
        }));

        manager.confirm(player);
        assertEquals(List.of("second"), ran);

        manager.start(player, Conversations.builder("gated").typewriterCps(0)
                .node("only", node -> node.body("?")
                        .response(r -> r.id("hidden").label("Hidden").when(p -> false).end()))
                .build());
        manager.confirm(player);
        assertFalse(manager.inConversation(player));
        assertEquals(List.of("second"), ran);
    }

    @Test
    @DisplayName("a second conversation, an unknown one or one started in combat doesn't start")
    void refusedStarts() {
        assertFalse(manager.start(player, (String) null));
        assertFalse(manager.start(player, "nowhere"));
        assertFalse(manager.start(player, new ConversationDefinition()));

        when(gamer.isInCombat()).thenReturn(true);
        assertFalse(manager.start(player, twoLines()));
        assertTrue(manager.start(player, twoLines(), ConversationOptions.managedByCaller()));
        assertFalse(manager.start(player, twoLines()));
        assertFalse(manager.start(player, "talk"));
        assertFalse(manager.startGated(player, "talk").join());
    }

    @Test
    @DisplayName("a goto to a missing line ends the conversation, and a chained one starts afterwards")
    void danglingGotoEndsAndChainsStart() {
        final CompletableFuture<Boolean> dangling = gated("broken", Conversations.builder("broken").typewriterCps(0)
                .node("a", node -> node.body("...").response(r -> r.goTo("missing")))
                .build());
        manager.confirm(player);
        assertTrue(dangling.join());

        publish(Conversations.builder("second").typewriterCps(0).node("b", node -> node.body("Next")).build());
        final ConversationDefinition first = Conversations.builder("first").typewriterCps(0)
                .node("a", node -> node.body("First").response(r -> r.label("On")))
                .build();
        first.getNodes().getFirst().getData().getResponses().getFirst().getOutcome().setKind("start_conversation");
        first.getNodes().getFirst().getData().getResponses().getFirst().getOutcome().setConversationId("second");
        manager.start(player, first);
        manager.confirm(player);

        assertTrue(manager.inConversation(player));
        server.getPluginManager().assertEventFired(ConversationNodeEnterEvent.class,
                event -> event.getConversationId().equals("second"));
    }

    @Test
    @DisplayName("skipping takes each line's skip response, or the first, and gives up on a loop")
    void skippingTakesTheSkipResponse() {
        manager.start(player, Conversations.builder("skip").typewriterCps(0)
                .node("a", node -> node.body("Pick")
                        .response(r -> r.label("A").then(p -> ran.add("first")).goTo("b"))
                        .response(r -> r.label("B").onSkip().then(p -> ran.add("skip")).goTo("b")))
                .node("b", node -> node.body("Go on").response(r -> r.label("C").then(p -> ran.add("b")).end()))
                .build());

        manager.fastForward(player);

        assertEquals(List.of("skip", "b"), ran);
        assertFalse(manager.inConversation(player));

        final CompletableFuture<Boolean> loop = gated("loop", Conversations.builder("loop").typewriterCps(0)
                .node("a", node -> node.body("Again").response(r -> r.goTo("a")))
                .build());
        manager.fastForward(player);
        assertTrue(loop.join());
    }

    @Test
    @DisplayName("input waits for the typewriter, and for a held line's gate to lift")
    void inputWaitsForTheTypewriterAndTheGate() {
        manager.start(player, Conversations.builder("slow").typewriterCps(1)
                .node("a", node -> node.body("A long line to type out.").response(r -> r.label("Ok").end()))
                .build());
        assertFalse(manager.isAwaitingChoice(player));
        manager.confirm(player);
        manager.scroll(player, 1);
        manager.select(player, 0);
        assertTrue(manager.inConversation(player));
        manager.end(player);

        final boolean[] held = {true};
        manager.setGate((who, key) -> key.equals("camera") && held[0]);
        manager.start(player, Conversations.builder("held").typewriterCps(0)
                .node("a", node -> node.body("Look.").await("camera")).build());
        assertFalse(manager.isAwaitingChoice(player));
        held[0] = false;
        assertTrue(manager.isAwaitingChoice(player));
    }

    @Test
    @DisplayName("the drawn dialogue shows the typed part of the line, then the responses and hint")
    void theDrawnDialogue() {
        assertNull(manager.renderFor(player));
        manager.start(player, threeChoices(r -> { }));

        final String drawn = plain(manager.renderFor(player));
        assertTrue(drawn.contains("Choose"), drawn);
        assertTrue(drawn.contains("Second"), drawn);
        assertTrue(drawn.contains("to select"), drawn);
        manager.end(player);

        manager.start(player, Conversations.builder("slow").typewriterCps(1)
                .node("a", node -> node.speaker("Elder").body("Long ago, before the gate, there was only the sea and "
                        + "the people who sailed it from shore to shore.").response(r -> r.label("Listen").end()))
                .build());
        final String typing = plain(manager.renderFor(player));
        assertTrue(typing.contains("Elder"), typing);
        assertFalse(typing.contains("Listen"), typing);
        manager.end(player);

        manager.start(player, Conversations.builder("last").typewriterCps(0).node("a", node -> node.body("Bye")).build());
        assertTrue(plain(manager.renderFor(player)).contains("to close"));
    }

    @Test
    @DisplayName("handing the conversation to a caller releases the freeze and the action bar")
    void handingOverReleasesThePresentation() {
        manager.start(player, twoLines());

        manager.manage(player);
        manager.manage(player);

        assertFrozen(false);
        assertTrue(manager.inConversation(player));
        assertNotNull(manager.renderFor(player));
    }

    @Test
    @DisplayName("published conversations are loaded by id, keeping the record's id when the body has none")
    void publishedConversationsLoad() {
        final ConversationDefinition unnamed = twoLines();
        unnamed.setId(null);
        when(content.findPublished(ContentType.CONVERSATION)).thenReturn(List.of(
                record("talk", unnamed),
                new ContentRecord("broken", ContentType.CONVERSATION, "broken", "{not json", 1),
                new ContentRecord("empty", ContentType.CONVERSATION, "empty", null, 1)));

        registry.reload();

        assertTrue(registry.get("talk").isPresent());
        assertTrue(registry.get("broken").isEmpty());
        assertTrue(manager.start(player, "talk"));
    }

    private CompletableFuture<Boolean> gated(String id, ConversationDefinition definition) {
        publish(definition);
        final PrimitiveData start = new PrimitiveData();
        start.setType("action.start_conversation");
        start.getParams().put("conversation", id);
        return handlers.runGating(player, start);
    }

    private void publish(ConversationDefinition definition) {
        final List<ContentRecord> records = new ArrayList<>(content.findPublished(ContentType.CONVERSATION));
        records.add(record(definition.getId(), definition));
        when(content.findPublished(ContentType.CONVERSATION)).thenReturn(records);
        registry.reload();
    }

    private static ContentRecord record(String id, ConversationDefinition definition) {
        try {
            return new ContentRecord(id, ContentType.CONVERSATION, id,
                    new ObjectMapper().writeValueAsString(definition), 1);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private ConversationDefinition twoLines() {
        return Conversations.builder("talk").typewriterCps(0)
                .node("hello", node -> node.speaker("Guard").body("Halt!")
                        .response(r -> r.label("Hello").goTo("bye"))
                        .response(r -> r.label("Leave").goTo("bye")))
                .node("bye", node -> node.body("Move along."))
                .build();
    }

    private ConversationDefinition threeChoices(Consumer<ConvResponse> firstExtra) {
        final ConversationDefinition definition = Conversations.builder("choices").typewriterCps(0)
                .node("a", node -> node.body("Choose")
                        .response(r -> r.label("First").end())
                        .response(r -> r.label("Second").end())
                        .response(r -> r.label("Third").end()))
                .build();
        final List<ConvResponse> responses = definition.getNodes().getFirst().getData().getResponses();
        final String[] tags = {"first", "second", "third"};
        for (int i = 0; i < responses.size(); i++) {
            final PrimitiveData record = new PrimitiveData();
            record.setType("test.record");
            record.getParams().putAll(Map.of("tag", tags[i]));
            responses.get(i).getActions().add(record);
        }
        firstExtra.accept(responses.getFirst());
        return definition;
    }

    private void assertFrozen(boolean frozen) {
        final AttributeInstance speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        assertEquals(frozen, speed.getModifiers().stream()
                .anyMatch(modifier -> modifier.getKey().getKey().equals("conversation_freeze")));
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
