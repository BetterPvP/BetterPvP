package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.listeners.ThrowableItemListener;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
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
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Flesh Hook charges while right click is held and throws on letting go, tolerating the hold detector missing a tick
 * of the hold, most of all right after the click.
 */
@DisplayName("Flesh Hook")
class FleshHookTest {

    private PlayerMock brute;
    private FleshHookInteraction fleshHook;
    private InteractionContext context;
    private final List<Float> thrownAt = new ArrayList<>();
    private boolean holding = true;
    private long now = 1_000_000L;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        brute = server.addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final FleshHook skill = new FleshHook(champions, mock(ChampionsManager.class), mock(RunningSkills.class)) {
            @Override
            public boolean isHolding(Player player) {
                return true;
            }
        };
        skill.loadConfig();

        fleshHook = new FleshHookInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(ClientManager.class), mock(ThrowableHandler.class), mock(DamageEventProcessor.class),
                mock(EffectManager.class, RETURNS_DEEP_STUBS), mock(ChannelInterrupts.class),
                player -> holding, () -> now) {
            @Override
            List<Hook> release(Player player, int level, float charge, UnaryOperator<ProjectileModifiers> change) {
                thrownAt.add(charge);
                return List.of();
            }
        };
        context = new InteractionContext();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private InteractionResult click() {
        return fleshHook.fire(brute, 1, context, new Vector(1, 0, 0), UnaryOperator.identity());
    }

    /** One server tick: 50 ms pass, then the charge ticks. */
    private InteractionResult tick() {
        now += 50;
        return fleshHook.tick(brute, 1, context);
    }

    @Test
    @DisplayName("the hook charges while right click is held and is thrown on letting go, not on the first tick")
    void chargesWhileHeldThrowsOnRelease() {
        assertInstanceOf(InteractionResult.Running.class, click());
        for (int i = 1; i <= 20; i++) {
            assertInstanceOf(InteractionResult.Running.class, tick(), "still charging at tick " + i);
        }
        assertTrue(thrownAt.isEmpty(), "nothing thrown while held");

        holding = false;
        InteractionResult result = tick();
        while (result instanceof InteractionResult.Running && thrownAt.isEmpty()) {
            result = tick();
        }
        assertSame(InteractionResult.Success.ADVANCE, result);
        assertEquals(1, thrownAt.size(), "thrown once on letting go");
        assertTrue(thrownAt.getFirst() > 0, "thrown at the charge reached");
    }

    @Test
    @DisplayName("the hold detector reporting let go right after the click does not throw the hook")
    void detectorLateAfterClick() {
        holding = false;
        click();
        assertInstanceOf(InteractionResult.Running.class, tick(), "the first tick keeps charging");
        assertInstanceOf(InteractionResult.Running.class, tick());
        holding = true;
        for (int i = 0; i < 10; i++) {
            assertInstanceOf(InteractionResult.Running.class, tick());
        }
        assertTrue(thrownAt.isEmpty());
    }

    @Test
    @DisplayName("a missed tick of the hold detector mid-charge does not throw the hook")
    void detectorFlickerTolerated() {
        click();
        tick();
        holding = false;
        for (int i = 0; i < 5; i++) {
            assertInstanceOf(InteractionResult.Running.class, tick(), "within the hold gap");
        }
        holding = true;
        assertInstanceOf(InteractionResult.Running.class, tick());
        assertTrue(thrownAt.isEmpty());
    }

    @Test
    @DisplayName("letting go throws the hook once the hold gap has passed, no later")
    void throwsRightAfterGap() {
        click();
        tick();
        holding = false;
        int ticks = 0;
        InteractionResult result;
        do {
            result = tick();
            ticks++;
        } while (result instanceof InteractionResult.Running && ticks < 20);
        assertEquals(1, thrownAt.size());
        assertTrue(ticks * 50L > FleshHookInteraction.HOLD_GAP_MS, "not before the gap");
        assertTrue(ticks * 50L <= FleshHookInteraction.HOLD_GAP_MS + 50, "right after the gap");
    }

    @Test
    @DisplayName("Grappling Hook charges the same way: a late hold detector does not throw it on the click")
    void grapplingHookKeepsCharging() {
        final GrapplingHookInteraction grapple = new GrapplingHookInteraction(fleshHook);
        holding = false;
        assertInstanceOf(InteractionResult.Running.class,
                grapple.fire(brute, 1, context, new Vector(1, 0, 0), UnaryOperator.identity()));
        now += 50;
        assertInstanceOf(InteractionResult.Running.class, grapple.tick(brute, 1, context));
        holding = true;
        for (int i = 0; i < 10; i++) {
            now += 50;
            assertInstanceOf(InteractionResult.Running.class, grapple.tick(brute, 1, context));
        }
    }

    @Test
    @DisplayName("A hook stops where it strikes a block, side faces included, and Grappling Hook pulls to that point")
    void hookStopsWhereItStrikes() {
        final World world = brute.getWorld();
        brute.teleport(new Location(world, 0.5, 100, 0.5));
        final FleshHookInteraction.Hook hook = fleshHook.throwHook(brute, 1, new Vector(1, 0, 0),
                ProjectileModifiers.SINGLE, 0.5f);
        assertTrue(hook.getThrowable().isStopAtBlocks(), "a wall it flies into is where it lands");
        assertTrue(hook.getThrowable().isCollideGround());

        // The hook struck the side of a wall six blocks east, high up and at its foot
        final GrapplingHookInteraction grapple = new GrapplingHookInteraction(fleshHook);
        final FleshHookInteraction.Hook high = grapple.throwHook(brute, 1, new Vector(1, 0, 0),
                ProjectileModifiers.SINGLE, 0.5f);
        grapple.grounded(high, new Location(world, 6.0, 104.5, 0.5));
        final Vector towardHigh = brute.getVelocity();
        assertFalse(high.inFlight(), "the grapple ends where it struck");

        brute.setVelocity(new Vector());
        final FleshHookInteraction.Hook low = grapple.throwHook(brute, 1, new Vector(1, 0, 0),
                ProjectileModifiers.SINGLE, 0.5f);
        grapple.grounded(low, new Location(world, 6.0, 100.0, 0.5));
        final Vector towardLow = brute.getVelocity();

        assertTrue(towardHigh.getX() > 0 && towardLow.getX() > 0, "pulled toward the wall");
        assertTrue(towardHigh.getY() > towardLow.getY(), "pulled up to the point it struck, not its foot");
    }

    @Test
    @DisplayName("A Grappling Hook flown into the side of a wall stops there and pulls the brute to that point")
    void grapplingHookStopsAtASideFace() {
        final World world = brute.getWorld();
        brute.teleport(new Location(world, 0.5, 100, 0.5));
        final GrapplingHookInteraction grapple = new GrapplingHookInteraction(fleshHook);
        final FleshHookInteraction.Hook hook = grapple.throwHook(brute, 1, new Vector(1, 0, 0),
                ProjectileModifiers.SINGLE, 0.5f);
        final ThrowableItem throwable = hook.getThrowable();

        // Last check it was flying east at x 5; the server has since moved it into the wall at x 6 and zeroed its
        // speed into the wall, so it would drop down the wall and bounce off the floor
        throwable.setLastLocation(new Location(world, 5.0, 101.5, 0.5));
        throwable.setLastVelocity(new Vector(1.5, 0, 0));
        throwable.getItem().teleport(new Location(world, 6.0 - ThrowableItemListener.ITEM_HALF_SIZE, 101.5, 0.5));
        throwable.getItem().setVelocity(new Vector(0, -0.04, 0));
        final Block wall = world.getBlockAt(6, 101, 0);
        wall.setType(Material.STONE);
        final Vector contact = new Vector(6.0, 101.5 + ThrowableItemListener.ITEM_HALF_SIZE, 0.5);
        final ThrowableItemListener throwables = new ThrowableItemListener(
                new ConstructorGraph(Map.of()).get(ThrowableHandler.class),
                // The wall is only in the way of a line heading east
                (start, direction, distance) -> direction.getX() > 0.5
                        ? new RayTraceResult(contact, wall, BlockFace.WEST) : null);

        assertTrue(throwables.checkBlockCollision(throwable), "the side face is a hit");
        assertFalse(hook.inFlight(), "the grapple ends where it struck");
        final Vector towardContact = brute.getVelocity();

        brute.setVelocity(new Vector());
        grapple.pull(brute, new Location(world, 6.0, 100.0, 0.5));
        final Vector towardFoot = brute.getVelocity();

        assertTrue(towardContact.getX() > 0, "pulled toward the wall");
        assertTrue(towardContact.getY() > towardFoot.getY(), "pulled to the point it struck, not the wall's foot");
    }
}
