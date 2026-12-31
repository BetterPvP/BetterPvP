package me.mykindos.betterpvp.core.world.settler.presence;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.brauw.golem.api.HeldItemPart;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.ShownBone;
import io.papermc.paper.datacomponent.DataComponentTypes;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import me.mykindos.betterpvp.core.world.settler.SettlerTool;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettlerToolsTest {

    private static final SettlerTool HAMMER = tool("hammer");
    private static final SettlerTool SAW = tool("saw");

    private final SettlerFixture settlers = new SettlerFixture();
    private final SettlerWorld fixture = settlers.fixture;
    private final Location post = fixture.at(10, 64, 0);
    private final HeldItemPart hand = mock(HeldItemPart.class);
    private final MockedStatic<ItemStack> items = mockStatic(ItemStack.class);
    private final List<NamespacedKey> held = new ArrayList<>();
    private Player watcher;

    private static SettlerTool tool(String name) {
        return new SettlerTool(new NamespacedKey("betterpvp", "item/tool/" + name), ToolHand.MODEL + ":" + name);
    }

    @BeforeEach
    void setUp() {
        settlers.modelInstalled();
        final ShownBone arm = mock(ShownBone.class);
        final ShownBone grip = mock(ShownBone.class);
        when(fixture.model.getBone("right_arm")).thenReturn(Optional.of(arm));
        when(fixture.model.getBone("tool")).thenReturn(Optional.of(grip));
        when(arm.add(ToolHand.MODEL, "tool_arm")).thenReturn(Optional.of(mock(ShownBone.class)));
        when(grip.getPart(HeldItemPart.class)).thenReturn(Optional.of(hand));
        items.when(() -> ItemStack.of(Material.PAPER)).thenAnswer(invocation -> {
            final ItemStack item = mock(ItemStack.class);
            doAnswer(set -> held.add(set.getArgument(1)))
                    .when(item).setData(eq(DataComponentTypes.ITEM_MODEL), any(NamespacedKey.class));
            return item;
        });
        watcher = fixture.watcher();
    }

    @AfterEach
    void close() {
        items.close();
        settlers.close();
    }

    private void tools(SettlerTool... tools) {
        settlers.look = new SettlerLook(SettlerFixture.MODEL, null, "idle", "walk", "work", 1, List.of(tools));
    }

    private SettlerNPC spawn(Settler settler) {
        settlers.install();
        settlers.materialize(settler);
        return settlers.npc(settler);
    }

    private SettlerNPC atPost(SettlerTool... tools) {
        tools(tools);
        final SettlerNPC npc = spawn(settlers.working("farm", post));
        fixture.tick(npc, 1);
        fixture.moveBodyTo(post);
        fixture.tick(npc, 1);
        return npc;
    }

    /** Waits until the tool is changed for another one. */
    private void changeTool(SettlerNPC npc) {
        fixture.advance(40_001);
        fixture.tick(npc, 1);
        fixture.advance(2_501);
        fixture.tick(npc, 1);
    }

    @Test
    void atItsPostItPullsOutAToolAndWorksWithIt() {
        atPost(HAMMER);

        assertEquals(List.of(HAMMER.getItem()), held);
        verify(hand).setItem(any());
        verify(fixture.animations).play(SettlerWorld.clip(ToolHand.PULL_OUT));
        verify(fixture.animations).play(SettlerWorld.clip("hammer"));
        verify(fixture.animations, never()).play(SettlerWorld.clip("work"));
    }

    @Test
    void theToolGrowsAboveTheWorkClipWhichRepeats() {
        atPost(HAMMER);

        final ArgumentCaptor<Play> plays = ArgumentCaptor.forClass(Play.class);
        verify(fixture.animations, atLeast(1)).play(plays.capture());
        for (Play play : plays.getAllValues()) {
            final boolean moving = play.getAnimation().equals(ToolHand.PULL_OUT);
            assertEquals(moving, play.getLayer() != null, play.getAnimation());
            assertEquals(!moving, play.getLoop() != null, play.getAnimation());
        }
    }

    @Test
    void onTheWayItsToolIsInThePocket() {
        tools(HAMMER);
        final SettlerNPC npc = spawn(settlers.working("farm", post));
        fixture.tick(npc, 5);

        verify(fixture.animations).play(SettlerWorld.clip(ToolHand.POCKET));
        verify(fixture.animations, never()).play(SettlerWorld.clip(ToolHand.PULL_OUT));
        verify(fixture.animations, never()).play(SettlerWorld.clip(ToolHand.PUT_AWAY));
        verify(hand, never()).setItem(any());
    }

    @Test
    void talkingToItPutsTheToolAwayAndItComesOutAgainAfterwards() {
        final SettlerNPC npc = atPost(HAMMER);
        clearInvocations(fixture.animations);

        npc.attend(watcher);
        fixture.tick(npc, 2);
        verify(fixture.animations).play(SettlerWorld.clip(ToolHand.PUT_AWAY));
        verify(fixture.animations).stop("hammer");
        verify(fixture.animations, never()).play(SettlerWorld.clip(ToolHand.PULL_OUT));

        fixture.advance(4_001);
        fixture.tick(npc, 3);
        verify(fixture.animations).play(SettlerWorld.clip(ToolHand.PULL_OUT));
    }

    @Test
    void whenItsWorkEndsItPutsTheToolAwayOnce() {
        final SettlerNPC npc = atPost(HAMMER);
        settlers.way("farm");

        npc.replan();
        fixture.tick(npc, 5);

        verify(fixture.animations).play(SettlerWorld.clip(ToolHand.PUT_AWAY));
        verify(fixture.animations).play(SettlerWorld.clip(ToolHand.PULL_OUT));
    }

    @Test
    void sentElsewhereItPutsTheToolAwayBeforeItWalks() {
        final SettlerNPC npc = atPost(HAMMER);
        settlers.way("farm", fixture.at(-10, 64, 0));
        clearInvocations(fixture.animations);

        npc.replan();
        fixture.tick(npc, 2);

        final InOrder order = inOrder(fixture.animations);
        order.verify(fixture.animations).play(SettlerWorld.clip(ToolHand.PUT_AWAY));
        order.verify(fixture.animations).play(SettlerWorld.clip("walk"));
    }

    @Test
    void itPutsOneToolAwayBeforeItPullsOutADifferentOne() {
        final SettlerNPC npc = atPost(HAMMER, SAW);
        clearInvocations(fixture.animations);

        fixture.advance(40_001);
        fixture.tick(npc, 5);
        verify(fixture.animations).play(SettlerWorld.clip(ToolHand.PUT_AWAY));
        verify(fixture.animations).play(SettlerWorld.clip("idle"));
        verify(fixture.animations, never()).play(SettlerWorld.clip(ToolHand.PULL_OUT));

        fixture.advance(2_501);
        fixture.tick(npc, 1);
        verify(fixture.animations).play(SettlerWorld.clip(ToolHand.PULL_OUT));
        for (int i = 0; i < 10; i++) {
            changeTool(npc);
        }
        assertEquals(12, held.size());
        for (int i = 1; i < held.size(); i++) {
            assertNotEquals(held.get(i - 1), held.get(i));
        }
    }

    @Test
    void withOneToolItKeepsWorking() {
        final SettlerNPC npc = atPost(HAMMER);
        changeTool(npc);

        assertEquals(1, held.size());
        verify(fixture.animations, never()).play(SettlerWorld.clip(ToolHand.PUT_AWAY));
    }

    @Test
    void withoutToolsItPlaysTheLooksWorkClip() {
        atPost();

        verify(fixture.animations).play(SettlerWorld.clip("work"));
        verify(fixture.model, never()).getBone(anyString());
    }

    @Test
    void aToolWithoutItsClipIsLeftOut() {
        when(fixture.models.hasClip(any(), eq(SAW.getWorkAnimation()))).thenReturn(false);
        final SettlerNPC npc = atPost(HAMMER, SAW);
        changeTool(npc);

        assertEquals(List.of(HAMMER.getItem()), held);
    }

    @Test
    void withoutTheToolsOwnModelItPlaysTheLooksWorkClip() {
        when(fixture.model.getBone("tool")).thenReturn(Optional.empty());
        atPost(HAMMER);

        verify(fixture.animations).play(SettlerWorld.clip("work"));
        assertTrue(held.isEmpty());
    }

    @Test
    void golemGetsTheModelThatTheClipsAndTheHandComeFrom(@TempDir Path golem) throws IOException {
        ToolHand.install(golem);
        ToolHand.install(golem);

        final JsonObject model = JsonParser.parseString(Files.readString(golem.resolve(ToolHand.FILE))).getAsJsonObject();
        assertEquals(0, model.getAsJsonArray("elements").size(), "Bones only, so the resource pack doesn't need it");
        assertTrue(names(model.getAsJsonArray("groups")).containsAll(Set.of("right_arm", "tool_arm", "ir_tool")));
        assertTrue(names(model.getAsJsonArray("animations"))
                .containsAll(Set.of(ToolHand.POCKET, ToolHand.PULL_OUT, ToolHand.PUT_AWAY)));
    }

    private static Set<String> names(JsonArray from) {
        return StreamSupport.stream(from.spliterator(), false)
                .map(entry -> entry.getAsJsonObject().get("name").getAsString())
                .collect(Collectors.toSet());
    }
}
