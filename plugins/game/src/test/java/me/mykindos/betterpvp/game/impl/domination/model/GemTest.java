package me.mykindos.betterpvp.game.impl.domination.model;

import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.controller.GameController;
import me.mykindos.betterpvp.game.impl.domination.model.attribute.GemScoreAttribute;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Firework;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Constructor;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A Domination gem: picking it up scores the player's team the gem score and credits the player, and the gem goes
 * dark for a minute before it can be taken again.
 */
@DisplayName("A Domination gem")
class GemTest {

    private final GameController controller = mock(GameController.class);
    private final Domination game = mock(Domination.class, RETURNS_DEEP_STUBS);
    private final StatManager stats = mock(StatManager.class);
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    /** The block the gem sits on, which is all of the world the rules read. */
    private final AtomicReference<Material> pedestal = new AtomicReference<>(Material.STONE);
    /** Held here, since a location only keeps its world weakly. */
    private World world;
    private ServerMock server;
    private Gem gem;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        server = MockBukkit.mock();
        // The gem's display and fireworks need entities MockBukkit doesn't fully implement, so the world is a stand-in
        world = mock(World.class);
        final Block above = mock(Block.class);
        final Block below = mock(Block.class);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(above);
        when(world.getBlockAt(any(Location.class))).thenReturn(above);
        when(above.getRelative(BlockFace.DOWN)).thenReturn(below);
        doAnswer(call -> {
            pedestal.set(call.getArgument(0));
            return null;
        }).when(below).setType(any(Material.class));
        when(world.spawn(any(Location.class), eq(ItemDisplay.class), any(Consumer.class))).thenReturn(mock(ItemDisplay.class));
        final Firework firework = mock(Firework.class);
        when(firework.getFireworkMeta()).thenReturn(mock(FireworkMeta.class));
        when(firework.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(world.spawn(any(Location.class), eq(Firework.class))).thenReturn(firework);

        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        final Constructor<GemScoreAttribute> constructor = GemScoreAttribute.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        final GemScoreAttribute gemScore = constructor.newInstance();
        gemScore.setValue(150);
        when(game.getConfiguration().getGemScoreAttribute()).thenReturn(gemScore);
        gem = new Gem(new Location(world, 10, 65, 10), plugin, controller, game, stats);
        gem.activate();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is up on an emerald block when activated")
    void isUpOnEmerald() {
        assertTrue(gem.isEnabled());
        assertEquals(Material.EMERALD_BLOCK, pedestal.get());
    }

    @Test
    @DisplayName("taken, it scores the player's team the gem score and credits the player")
    void takenItScores() {
        final PlayerMock player = taker();

        gem.use(player);

        verify(controller).addPoints(red, 150);
        verify(stats).incrementGameMapStat(eq(player.getUniqueId()), any(), eq(150L));
    }

    @Test
    @DisplayName("taken, it goes dark on iron for a minute and then comes back")
    void takenItRestsForAMinute() {
        gem.use(taker());
        assertFalse(gem.isEnabled());
        assertEquals(Material.IRON_BLOCK, pedestal.get());

        server.getScheduler().performTicks(60 * 20 - 1);
        assertFalse(gem.isEnabled());

        server.getScheduler().performTicks(1);
        assertTrue(gem.isEnabled());
        assertEquals(Material.EMERALD_BLOCK, pedestal.get());
    }

    @Test
    @DisplayName("torn down, it leaves iron and doesn't come back")
    void tornDownItStaysDown() {
        gem.use(taker());

        gem.tearDown();
        server.getScheduler().performTicks(60 * 20);

        assertFalse(gem.isEnabled());
        assertEquals(Material.IRON_BLOCK, pedestal.get());
    }

    private PlayerMock taker() {
        final PlayerMock player = server.addPlayer();
        when(game.getPlayerTeam(player)).thenReturn(red);
        return player;
    }

}
