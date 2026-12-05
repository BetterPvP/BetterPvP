package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Maelstrom's channel runs only while the brute holds right click, tolerating the hold detector missing a tick, and
 * never past its duration.
 */
@DisplayName("Maelstrom")
class MaelstromTest {

    private final WhirlwindSwordInteraction whirlwind = mock(WhirlwindSwordInteraction.class);
    private final EffectManager effects = mock(EffectManager.class, RETURNS_DEEP_STUBS);
    private PlayerMock brute;
    private MaelstromInteraction maelstrom;
    private InteractionContext context;
    private boolean holding = true;
    private long now = 1_000_000L;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        brute = server.addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final WhirlwindSword skill = new WhirlwindSword(champions, mock(ChampionsManager.class)) {
            @Override
            public boolean isHolding(Player player) {
                return true;
            }
        };
        skill.loadConfig();
        when(whirlwind.getSkill()).thenReturn(skill);

        maelstrom = new MaelstromInteraction(whirlwind, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(ChannelInterrupts.class), effects, 3.0, 0.5, 0.4, player -> holding, () -> now);
        context = new InteractionContext();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** One server tick: 50 ms pass, then the channel ticks. */
    private InteractionResult tick() {
        now += 50;
        return maelstrom.tick(brute, 1, context);
    }

    @Test
    @DisplayName("the channel keeps going while right click is held, pulsing every 0.5 s")
    void continuesWhileHeld() {
        assertInstanceOf(InteractionResult.Running.class, maelstrom.start(brute, 1, context));
        for (int i = 1; i < 30; i++) {
            assertInstanceOf(InteractionResult.Running.class, tick(), "still held at tick " + i);
        }
        // The pulse on the click, then at ticks 10 and 20
        verify(whirlwind, times(3)).whirl(eq(brute), eq(1), eq(0.4));
    }

    @Test
    @DisplayName("a missed tick of the hold detector does not end the channel")
    void detectorFlickerTolerated() {
        maelstrom.start(brute, 1, context);
        tick();
        holding = false;
        for (int i = 0; i < 5; i++) {
            assertInstanceOf(InteractionResult.Running.class, tick(), "within the hold gap");
        }
        holding = true;
        assertInstanceOf(InteractionResult.Running.class, tick());
    }

    @Test
    @DisplayName("letting go of right click ends the channel once the hold gap has passed")
    void endsAfterRelease() {
        maelstrom.start(brute, 1, context);
        tick();
        holding = false;
        InteractionResult result = tick();
        int ticks = 1;
        while (result instanceof InteractionResult.Running && ticks < 20) {
            result = tick();
            ticks++;
        }
        assertSame(InteractionResult.Success.ADVANCE, result);
        assertTrue(ticks * 50L > MaelstromInteraction.HOLD_GAP_MS, "not before the gap");
        assertTrue(ticks * 50L <= MaelstromInteraction.HOLD_GAP_MS + 50, "right after the gap");

        maelstrom.end(brute, 1, context, result);
        verify(effects).removeEffect(brute, EffectTypes.SLOWNESS, maelstrom.getSkill().getName());
    }

    @Test
    @DisplayName("a held channel ends at its 3 s duration")
    void cappedAtDuration() {
        maelstrom.start(brute, 1, context);
        for (int i = 1; i < maelstrom.channelTicks(); i++) {
            assertInstanceOf(InteractionResult.Running.class, tick());
        }
        assertSame(InteractionResult.Success.ADVANCE, tick());
        verify(whirlwind, times(6)).whirl(eq(brute), anyInt(), anyDouble());
    }
}
