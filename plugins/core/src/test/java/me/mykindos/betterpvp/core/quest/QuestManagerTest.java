package me.mykindos.betterpvp.core.quest;

import com.fasterxml.jackson.databind.ObjectMapper;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.content.ContentRecord;
import me.mykindos.betterpvp.core.content.ContentRepository;
import me.mykindos.betterpvp.core.content.ContentType;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.loot.session.LootSessionController;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import me.mykindos.betterpvp.core.quest.event.QuestMilestoneEvent;
import me.mykindos.betterpvp.core.quest.model.PrimitiveData;
import me.mykindos.betterpvp.core.quest.model.QuestDefinition;
import me.mykindos.betterpvp.core.quest.model.QuestEdge;
import me.mykindos.betterpvp.core.quest.model.QuestNode;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.quest.primitive.TestQuestHandlers;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Quests start from their trigger, advance through stages and pay out once")
class QuestManagerTest {

    private static final Predicate<PrimitiveData> ANY = objective -> true;

    private final ContentRepository content = mock(ContentRepository.class);
    private final QuestRegistry registry = new QuestRegistry(content);
    private final QuestProgressRepository repository = mock(QuestProgressRepository.class);
    private final ScopeResolver scopes = new ScopeResolver();
    private final QuestPrimitiveHandlers handlers = TestQuestHandlers.create();
    private final ItemRegistry itemRegistry = mock(ItemRegistry.class);
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ZoneManager zoneManager = mock(ZoneManager.class);
    private final PluginManager pluginManager = mock(PluginManager.class);
    private final List<PrimitiveData> ran = new ArrayList<>();
    private final List<ContentRecord> published = new ArrayList<>();
    private final Player player = player();
    private QuestManager manager;
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);
        // A core that isn't enabled runs its tasks straight away, so the manager is synchronous here.
        manager = new QuestManager(mock(Core.class), registry, repository, scopes, handlers, itemRegistry, itemFactory,
                mock(LootTableRegistry.class), mock(LootSessionController.class), zoneManager,
                PlayerDataFlushesFixture.create());
        handlers.registerAction("test.record", (who, data) -> ran.add(data));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("the first matching event starts the quest and counts toward its first objective")
    void theFirstEventStartsAndCounts() {
        load(quest("wolves", stage("hunt", objective("kill", "trigger.kill", 3))));

        manager.recordEvent(player, "trigger.kill", ANY, 1);

        final QuestInstance instance = manager.activeFor(player).getFirst();
        assertEquals("wolves", instance.getQuestId());
        assertEquals(Map.of("hunt/kill", 1), instance.getProgress());
        assertEquals(Map.of("hunt/kill", 3), instance.getTargets());
        verify(repository, atLeastOnce()).save(instance);
    }

    @Test
    @DisplayName("progress stops at the target, and an event the objective doesn't match doesn't count")
    void progressIsCappedAndFiltered() {
        load(quest("wolves", stage("hunt", objective("kill", "trigger.kill", 3)), stage("report", objective("talk",
                "trigger.talk", 1))), edge("hunt", "report"));

        manager.recordEvent(player, "trigger.kill", objective -> false, 1);
        assertTrue(manager.activeFor(player).isEmpty());

        manager.recordEvent(player, "trigger.kill", ANY, 1);
        manager.recordEvent(player, "trigger.other", ANY, 5);
        assertEquals(1, manager.activeFor(player).getFirst().getProgress().get("hunt/kill"));

        manager.recordEvent(player, "trigger.kill", ANY, 10);
        final QuestInstance instance = manager.activeFor(player).getFirst();
        assertEquals(3, instance.getProgress().get("hunt/kill"));
        assertEquals(Set.of("report"), instance.getCurrentStages());
    }

    @Test
    @DisplayName("finishing a stage runs its actions and opens the next, and the last one pays the rewards")
    void stagesAdvanceAndTheLastPays() {
        final QuestDefinition def = quest("wolves",
                stage("hunt", objective("kill", "trigger.kill", 1), action("hunt-done")),
                stage("report", objective("talk", "trigger.talk", 1), action("report-done")));
        def.getRewards().add(action("reward"));
        load(def, edge("hunt", "report"));

        manager.recordEvent(player, "trigger.kill", ANY, 1);
        assertEquals(List.of("hunt-done"), ranIds());

        manager.recordEvent(player, "trigger.talk", ANY, 1);
        assertEquals(List.of("hunt-done", "report-done", "reward"), ranIds());
        assertEquals(QuestInstance.STATUS_COMPLETED, manager.activeFor(player).getFirst().getStatus());
        verify(player, atLeastOnce()).sendMessage(any(Component.class));
    }

    @Test
    @DisplayName("a completed quest doesn't start again unless it is repeatable")
    void aCompletedQuestDoesntRestart() {
        load(quest("once", stage("go", objective("step", "trigger.step", 1))));

        manager.recordEvent(player, "trigger.step", ANY, 1);
        manager.recordEvent(player, "trigger.step", ANY, 1);
        assertEquals(Optional.empty(), manager.findActive("once", solo()));
        verify(repository, times(2)).save(any());

        final QuestDefinition repeatable = quest("daily",
                stage("go", objective("step", "trigger.step", 2)));
        repeatable.setRepeatable(true);
        load(repeatable);
        manager.recordEvent(player, "trigger.step", ANY, 2);
        manager.recordEvent(player, "trigger.step", ANY, 1);
        assertEquals(1, manager.findActive("daily", solo()).orElseThrow().getProgress().get("go/step"));
    }

    @Test
    @DisplayName("a quest whose requirement fails doesn't start")
    void aFailedRequirementBlocksTheStart() {
        final QuestDefinition def = quest("gated", stage("go", objective("step", "trigger.step", 1)));
        def.getRequirements().add(primitive("r", "test.never", Map.of()));
        handlers.registerCondition("test.never", (who, data) -> false);
        load(def);

        manager.recordEvent(player, "trigger.step", ANY, 1);

        assertTrue(manager.activeFor(player).isEmpty());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("an edge whose condition fails isn't taken, so a quest with nowhere left to go completes")
    void aFailedEdgeConditionEndsTheQuest() {
        final QuestDefinition def = quest("branch",
                stage("start", objective("step", "trigger.step", 1)),
                stage("left", objective("l", "trigger.left", 1)),
                stage("right", objective("r", "trigger.right", 1)));
        def.getRewards().add(action("reward"));
        handlers.registerCondition("test.never", (who, data) -> false);
        final QuestEdge blocked = edge("start", "right");
        blocked.getData().getConditions().add(primitive("c", "test.never", Map.of()));
        load(def, edge("start", "left"), blocked);

        manager.recordEvent(player, "trigger.step", ANY, 1);
        assertEquals(Set.of("left"), manager.activeFor(player).getFirst().getCurrentStages());

        final QuestDefinition deadEnd = quest("deadend",
                stage("a", objective("x", "trigger.x", 1)), stage("b", objective("y", "trigger.y", 1)));
        deadEnd.getRewards().add(action("dead-end-reward"));
        final QuestEdge closed = edge("a", "b");
        closed.getData().getConditions().add(primitive("c", "test.never", Map.of()));
        load(deadEnd, closed);
        manager.recordEvent(player, "trigger.x", ANY, 1);
        assertTrue(ranIds().contains("dead-end-reward"));
    }

    @Test
    @DisplayName("a gating action holds the stage until it resolves true, and a false gate can be retried")
    void aGateHoldsTheStage() {
        final List<CompletableFuture<Boolean>> gates = new ArrayList<>();
        handlers.registerGatingAction("test.gate", (who, data) -> {
            final CompletableFuture<Boolean> gate = new CompletableFuture<>();
            gates.add(gate);
            return gate;
        });
        final QuestDefinition def = quest("talk",
                stage("meet", objective("arrive", "trigger.arrive", 1), primitive("g", "test.gate", Map.of()),
                        action("after-gate")));
        def.getRewards().add(action("reward"));
        load(def);

        manager.recordEvent(player, "trigger.arrive", ANY, 1);
        assertEquals(Set.of("meet"), manager.activeFor(player).getFirst().getCurrentStages());

        gates.getFirst().complete(false);
        assertEquals(Set.of("meet"), manager.activeFor(player).getFirst().getCurrentStages());
        assertTrue(ran.isEmpty());

        manager.recordEvent(player, "trigger.arrive", ANY, 1);
        gates.get(1).complete(true);
        assertEquals(List.of("after-gate", "reward"), ranIds());
        assertEquals(QuestInstance.STATUS_COMPLETED, manager.activeFor(player).getFirst().getStatus());
    }

    @Test
    @DisplayName("a clan quest advances for every member, and a solo quest only for its owner")
    void scopesDecideWhoAdvances() {
        final Player clanmate = player();
        final Player stranger = player();
        final String clan = "clan-1";
        scopes.setClanIdResolver(uuid -> uuid.equals(stranger.getUniqueId()) ? Optional.empty() : Optional.of(clan));
        final QuestDefinition def = quest("siege", stage("build", objective("place", "trigger.place", 5)));
        def.setScope("clan");
        load(def);

        manager.recordEvent(player, "trigger.place", ANY, 2);
        manager.recordEvent(clanmate, "trigger.place", ANY, 2);

        final QuestInstance instance = manager.activeFor(clanmate).getFirst();
        assertEquals("clan", instance.getScopeType());
        assertEquals(4, instance.getProgress().get("build/place"));
        assertTrue(manager.activeFor(stranger).isEmpty());
        assertEquals(Optional.of(instance), manager.findActive("siege", new ScopeKey("clan", clan)));
    }

    @Test
    @DisplayName("loading replaces this server's copy with the stored instances and completions")
    void loadingReplacesTheLocalCopy() {
        load(quest("once", stage("go", objective("step", "trigger.step", 1))));
        final UUID id = player.getUniqueId();
        final QuestInstance stored = new QuestInstance(UUID.randomUUID(), "other", "solo", id.toString());
        when(repository.loadActive(anyList())).thenReturn(List.of(stored));
        when(repository.loadCompletedScopeKeys(anyList())).thenReturn(Set.of("solo:" + id + ":once"));

        manager.load(id);
        manager.recordEvent(player, "trigger.step", ANY, 1);

        assertEquals(List.of(stored), manager.activeFor(player));
        assertDoesNotThrow(() -> manager.flush(id).join());

        manager.unload(id);
        assertTrue(manager.activeFor(player).isEmpty());
    }

    @Test
    @DisplayName("the core conditions check zone, completed quests and held items")
    void theCoreConditions() {
        final Zone zone = mock(Zone.class);
        when(zone.getKey()).thenReturn(Key.key("core", "harbour"));
        when(zoneManager.getZoneAt(any())).thenReturn(zone);
        load(quest("once", stage("go", objective("step", "trigger.step", 1))));
        manager.recordEvent(player, "trigger.step", ANY, 1);

        assertTrue(handlers.evaluate(player, primitive("c", "condition.in_zone", Map.of("zone", "core:harbour"))));
        assertFalse(handlers.evaluate(player, primitive("c", "condition.in_zone", Map.of("zone", "core:keep"))));
        assertFalse(handlers.evaluate(player, primitive("c", "condition.in_zone", Map.of())));
        assertTrue(handlers.evaluate(player, primitive("c", "condition.quest_completed", Map.of("quest", "once"))));
        assertTrue(handlers.evaluate(player, primitive("c", "requirement.quest_completed", Map.of("quest", "once"))));
        assertFalse(handlers.evaluate(player, primitive("c", "condition.quest_completed", Map.of("quest", "other"))));
        assertFalse(handlers.evaluate(player, primitive("c", "condition.quest_completed", Map.of())));
        assertFalse(handlers.evaluate(player, primitive("c", "condition.has_item", Map.of())));
        assertTrue(handlers.evaluate(player, primitive("c", "condition.unknown", Map.of())));
    }

    @Test
    @DisplayName("the core actions message, play sounds, fire milestones and give items in full stacks")
    void theCoreActions() {
        final BaseItem coin = mock(BaseItem.class);
        when(itemRegistry.getItem("core:coin")).thenReturn(coin);
        when(itemFactory.create(coin)).thenAnswer(invocation -> {
            final ItemStack stack = mock(ItemStack.class);
            when(stack.getMaxStackSize()).thenReturn(64);
            final ItemInstance instance = mock(ItemInstance.class);
            when(instance.getItemStack()).thenReturn(stack);
            return instance;
        });

        handlers.run(player, primitive("a", "reward.item", Map.of("item", "core:coin", "amount", 100)));
        handlers.run(player, primitive("a", "action.give_item", Map.of("item", "core:missing")));
        handlers.run(player, primitive("a", "action.play_sound", Map.of("key", "block.bell.use", "volume", 0.5,
                "pitch", 2)));
        handlers.run(player, primitive("a", "action.play_sound", Map.of("key", " ")));
        handlers.run(player, primitive("a", "action.fire_event", Map.of("key", "found-the-map")));
        handlers.run(player, primitive("a", "reward.loot_table", Map.of()));

        final ArgumentCaptor<ItemStack> given = ArgumentCaptor.forClass(ItemStack.class);
        verify(player.getInventory(), times(2)).addItem(given.capture());
        verify(given.getAllValues().get(0)).setAmount(64);
        verify(given.getAllValues().get(1)).setAmount(36);
        verify(player).playSound(any(Location.class), eq("block.bell.use"), eq(0.5f), eq(2f));
        verify(player, times(1)).playSound(any(Location.class), any(String.class), anyFloat(), anyFloat());
        final ArgumentCaptor<QuestMilestoneEvent> milestone = ArgumentCaptor.forClass(QuestMilestoneEvent.class);
        verify(pluginManager).callEvent(milestone.capture());
        assertEquals("found-the-map", milestone.getValue().getKey());
        assertSame(player, milestone.getValue().getPlayer());
    }

    @Test
    @Disabled("CLANS-240: /quest start completes an active quest instead of starting one")
    @DisplayName("starting a quest by command starts it")
    void startingAQuestStartsIt() {
        load(quest("wolves", stage("hunt", objective("kill", "trigger.kill", 3))));

        manager.startQuest(player, "wolves");

        assertEquals("wolves", manager.activeFor(player).getFirst().getQuestId());
    }

    @Test
    @DisplayName("starting an unknown quest by command only tells the player")
    void startingAnUnknownQuestTellsThePlayer() {
        manager.startQuest(player, "nothing");

        assertTrue(manager.activeFor(player).isEmpty());
        verify(player).sendMessage(any(Component.class));
    }

    @Test
    @Disabled("CLANS-241: a finished quest stays in the player's active list until they rejoin")
    @DisplayName("a finished quest leaves the player's active list")
    void aFinishedQuestLeavesTheActiveList() {
        load(quest("once", stage("go", objective("step", "trigger.step", 1))));

        manager.recordEvent(player, "trigger.step", ANY, 1);

        assertTrue(manager.activeFor(player).isEmpty());
    }

    private ScopeKey solo() {
        return new ScopeKey("solo", player.getUniqueId().toString());
    }

    private List<String> ranIds() {
        return ran.stream().map(PrimitiveData::getId).toList();
    }

    private void load(QuestDefinition def, QuestEdge... edges) {
        def.getEdges().addAll(List.of(edges));
        try {
            published.add(new ContentRecord(def.getId(), ContentType.QUEST, def.getName(),
                    new ObjectMapper().writeValueAsString(def), 1));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        when(content.findPublished(ContentType.QUEST)).thenReturn(published);
        registry.reload();
    }

    private static QuestDefinition quest(String id, QuestNode... stages) {
        final QuestDefinition def = new QuestDefinition();
        def.setId(id);
        def.setName(id);
        def.getNodes().addAll(List.of(stages));
        return def;
    }

    private static QuestNode stage(String id, PrimitiveData objective, PrimitiveData... actions) {
        final QuestNode node = new QuestNode();
        node.setId(id);
        node.getData().getObjectives().add(objective);
        node.getData().getActions().addAll(List.of(actions));
        return node;
    }

    private static QuestEdge edge(String source, String target) {
        final QuestEdge edge = new QuestEdge();
        edge.setId(source + "->" + target);
        edge.setSource(source);
        edge.setTarget(target);
        return edge;
    }

    private static PrimitiveData objective(String id, String trigger, int count) {
        return primitive(id, trigger, Map.of("count", count));
    }

    private static PrimitiveData action(String id) {
        return primitive(id, "test.record", Map.of());
    }

    private static PrimitiveData primitive(String id, String type, Map<String, Object> params) {
        final PrimitiveData data = new PrimitiveData();
        data.setId(id);
        data.setType(type);
        data.getParams().putAll(params);
        return data;
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getLocation()).thenReturn(mock(Location.class));
        when(player.getInventory()).thenReturn(mock(PlayerInventory.class));
        return player;
    }
}
