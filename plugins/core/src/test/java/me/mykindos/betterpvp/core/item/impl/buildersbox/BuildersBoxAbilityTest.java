package me.mykindos.betterpvp.core.item.impl.buildersbox;

import dev.brauw.golem.api.Animations;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.format.Animation;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.RollCountFunction;
import me.mykindos.betterpvp.core.models.Models;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The Builder's Box")
class BuildersBoxAbilityTest {

    private final Core core = mock(Core.class);
    private final Models models = mock(Models.class);
    private final ShownModel box = mock(ShownModel.class);
    private final Animations animations = mock(Animations.class);
    private ServerMock server;
    private Player player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final World world = server.addSimpleWorld("world");
        world.getBlockAt(3, 63, 0).setType(Material.STONE);
        player = spy(server.addPlayer());
        doReturn(mock(AttributeInstance.class)).when(player).getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
        player.teleport(new Location(world, 0, 64, 0, -90, 20));
        final Block ground = world.getBlockAt(3, 63, 0);
        doReturn(new RayTraceResult(ground.getLocation().add(0.5, 1, 0.5).toVector())).when(player).rayTraceBlocks(anyDouble());
        when(core.isEnabled()).thenReturn(true);
        when(models.place(eq("builders_box"), any())).thenReturn(box);
        when(box.getAnimations()).thenReturn(animations);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("falls where the player looks and faces them, opens, stays open and then goes")
    void opens() {
        final InteractionActor actor = mock(InteractionActor.class);
        when(actor.getEntity()).thenReturn(player);
        final LootTable nothing = LootTable.builder().id("test").rollCountFunction(RollCountFunction.constant(0)).build();

        new BuildersBoxAbility(core, models, () -> nothing, "Test").execute(actor, new InteractionContext(), null, null);

        final ArgumentCaptor<Location> at = ArgumentCaptor.forClass(Location.class);
        verify(models).place(eq("builders_box"), at.capture());
        assertEquals(90, at.getValue().getYaw(), 0.01);
        verify(box).setDistance(512);
        verify(animations).play(held("fall"));
        verify(animations, never()).play(held("open"));

        server.getScheduler().performTicks(20);
        verify(animations).play(held("open"));
        verify(box, never()).remove();

        server.getScheduler().performTicks(130);
        verify(box).remove();
    }

    private static Play held(String animation) {
        return Play.builder().animation(animation).loop(Animation.Loop.HOLD).build();
    }
}
