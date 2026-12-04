package me.mykindos.betterpvp.champions.champions.skills.listeners;

import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionUseEvent;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * A skill on interactions goes through the same use event, gates and costs as a skill on listeners: an active skill
 * fires the use event and runs its steps inside it, a passive doesn't, a use its gate behaviour handles costs nothing,
 * and a delayed skill's cooldown starts once it ends.
 */
@DisplayName("Skills on interactions")
class SkillInteractionUseTest {

    private static boolean serverSet;

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final SkillLevelService levels = mock(SkillLevelService.class);
    private final SkillCosts costs = new SkillCosts(cooldowns, mock(EnergyService.class), SkillStatService.unmodified());
    private final SkillListener listener = new SkillListener(mock(ChampionsSkillManager.class),
            new SkillUseGates(new Unimpaired()), costs);
    private final Player player = mock(Player.class);
    private final InteractionActor actor = mock(InteractionActor.class);
    private final List<Event> fired = new ArrayList<>();

    @BeforeAll
    static void server() throws ReflectiveOperationException {
        if (Bukkit.getServer() == null) {
            serverField().set(null, mock(Server.class, RETURNS_DEEP_STUBS));
            serverSet = true;
        }
    }

    @AfterAll
    static void clearServer() throws ReflectiveOperationException {
        if (serverSet) {
            serverField().set(null, null);
            serverSet = false;
        }
    }

    private static Field serverField() throws NoSuchFieldException {
        final Field field = Bukkit.class.getDeclaredField("server");
        field.setAccessible(true);
        return field;
    }

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isOnline()).thenReturn(true);
        when(actor.getEntity()).thenReturn(player);
        when(levels.getEffectiveLevel(eq(player), any(Skill.class))).thenReturn(3);
        final PluginManager pluginManager = Bukkit.getPluginManager();
        // The use event goes through SkillListener's cost and activation steps, as the server would run them
        doAnswer(call -> {
            final Event event = call.getArgument(0);
            fired.add(event);
            if (event instanceof PlayerUseSkillEvent use) {
                listener.onUseSkill(use);
                listener.onFinishUseSkill(use);
            }
            return null;
        }).when(pluginManager).callEvent(any());
        readyCooldown(true);
    }

    @Test
    @DisplayName("an active skill fires the use event, pays its cooldown at its level and starts")
    void activeSkillUse() {
        final TestInteraction interaction = new TestInteraction(skill(SkillType.AXE, false), InteractionInputs.RIGHT_CLICK);

        final InteractionResult result = run(interaction, new InteractionContext());

        assertTrue(result.isSuccess());
        assertEquals(1, interaction.started);
        assertEquals(3, interaction.startedLevel);
        final SkillInteractionUseEvent event = assertInstanceOf(SkillInteractionUseEvent.class, fired.getFirst());
        assertFalse(event.isCancelled(), "the stats and quests watching at MONITOR see the use");
        assertEquals(3, event.getLevel());
        verify(cooldowns).use(eq(player), eq("Test"), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(), anyInt());
    }

    @Test
    @DisplayName("a skill still cooling down is refused and doesn't start")
    void cooldownRefuses() {
        readyCooldown(false);
        final TestInteraction interaction = new TestInteraction(skill(SkillType.AXE, false), InteractionInputs.RIGHT_CLICK);

        final InteractionResult result = run(interaction, new InteractionContext());

        assertEquals(InteractionResult.FailReason.COOLDOWN, ((InteractionResult.Fail) result).reason());
        assertEquals(0, interaction.started);
        assertTrue(((PlayerUseSkillEvent) fired.getFirst()).isCancelled());
    }

    @Test
    @DisplayName("a use the skill handles before its costs (a wall kick, a deblink) costs nothing and counts as no use")
    void handledBeforeCosts() {
        final TestInteraction interaction = new TestInteraction(skill(SkillType.AXE, false), InteractionInputs.RIGHT_CLICK);
        interaction.handled = InteractionResult.Success.ADVANCE;

        final InteractionResult result = run(interaction, new InteractionContext());

        assertSame(InteractionResult.Success.ADVANCE, result);
        assertEquals(0, interaction.started);
        assertTrue(((PlayerUseSkillEvent) fired.getFirst()).isCancelled());
        verify(cooldowns, never()).use(any(), any(), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(), anyInt());
    }

    @Test
    @DisplayName("a gate before the costs that cancels the use leaves the skill unstarted")
    void cancelledByAGate() {
        final Skill skill = skill(SkillType.AXE, false);
        when(skill.isEnabled()).thenReturn(false);
        final PluginManager pluginManager = Bukkit.getPluginManager();
        doAnswer(call -> {
            final Event event = call.getArgument(0);
            if (event instanceof PlayerUseSkillEvent use) {
                listener.onUseSkillDisabled(use);
                listener.onUseSkill(use);
                listener.onFinishUseSkill(use);
            }
            return null;
        }).when(pluginManager).callEvent(any());
        final TestInteraction interaction = new TestInteraction(skill, InteractionInputs.RIGHT_CLICK);

        final InteractionResult result = run(interaction, new InteractionContext());

        assertEquals(InteractionResult.FailReason.CONDITIONS, ((InteractionResult.Fail) result).reason());
        assertEquals(0, interaction.started);
    }

    @Test
    @DisplayName("a passive never fires the use event and goes straight to its behaviour")
    void passiveSkipsTheUseEvent() {
        final TestInteraction interaction = new TestInteraction(skill(SkillType.PASSIVE_A, false), InteractionInputs.DAMAGE_DEALT);

        final InteractionResult result = run(interaction, new InteractionContext());

        assertTrue(result.isSuccess());
        assertEquals(1, interaction.started);
        assertTrue(fired.isEmpty());
    }

    @Test
    @DisplayName("a player without the skill, or at level 0, is refused before anything fires")
    void noLevelNoUse() {
        when(levels.getEffectiveLevel(eq(player), any(Skill.class))).thenReturn(0);
        final TestInteraction interaction = new TestInteraction(skill(SkillType.AXE, false), InteractionInputs.RIGHT_CLICK);

        final InteractionResult result = run(interaction, new InteractionContext());

        assertFalse(result.isSuccess());
        assertTrue(fired.isEmpty());
        assertEquals(0, interaction.started);
    }

    @Test
    @DisplayName("a delayed skill's cooldown starts when its execution ends, not when it starts")
    void delayedCooldownStartsAtTheEnd() {
        final Skill skill = skill(SkillType.SWORD, true);
        final TestInteraction interaction = new TestInteraction(skill, InteractionInputs.RIGHT_CLICK);
        interaction.running = true;
        final InteractionContext context = new InteractionContext();

        final InteractionResult result = run(interaction, context);
        assertInstanceOf(InteractionResult.Running.class, result);
        verify(cooldowns, never()).use(any(), any(), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(), anyInt());

        interaction.then(actor, context, InteractionResult.Success.ADVANCE, null, null);
        verify(cooldowns, times(1)).use(eq(player), eq("Test"), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(), anyInt());
        assertEquals(1, interaction.ended);
    }

    @Test
    @DisplayName("a click skill also starts while sneaking, and not right after opening a door")
    void clickParity() {
        final TestInteraction interaction = new TestInteraction(skill(SkillType.AXE, false), InteractionInputs.RIGHT_CLICK);
        final List<InteractionChainNode> nodes = interaction.createNodes();
        assertEquals(List.of(InteractionInputs.RIGHT_CLICK, InteractionInputs.SHIFT_RIGHT_CLICK),
                nodes.stream().map(InteractionChainNode::getTriggerInput).toList());

        when(cooldowns.hasCooldown(player, "DoorAccess")).thenReturn(true);
        assertFalse(run(interaction, new InteractionContext()).isSuccess());
        assertTrue(fired.isEmpty());
    }

    @Test
    @DisplayName("ticks of a running execution go to tick, without firing the use event again")
    void ticksSkipTheUseEvent() {
        final TestInteraction interaction = new TestInteraction(skill(SkillType.SWORD, false), InteractionInputs.RIGHT_CLICK);
        interaction.running = true;
        final InteractionContext context = new InteractionContext();
        run(interaction, context);

        context.startExecution();
        interaction.execute(actor, context, null, null);

        assertEquals(1, interaction.ticks);
        assertEquals(1, fired.size());
    }

    // MARK: Helpers

    private InteractionResult run(TestInteraction interaction, InteractionContext context) {
        context.startExecution();
        context.set(InputMeta.FIRST_RUN, true);
        return interaction.execute(actor, context, null, null);
    }

    private void readyCooldown(boolean ready) {
        when(cooldowns.use(eq(player), eq("Test"), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(),
                anyInt())).thenReturn(ready);
        when(cooldowns.hasCooldown(player, "Test")).thenReturn(!ready);
    }

    private static Skill skill(SkillType type, boolean delayed) {
        final Skill skill = mock(Skill.class, withSettings().extraInterfaces(CooldownSkill.class));
        when(skill.getName()).thenReturn("Test");
        when(skill.getType()).thenReturn(type);
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(skill.getDisplayName()).thenReturn(Component.text("Test"));
        when(skill.isEnabled()).thenReturn(true);
        when(((CooldownSkill) skill).getCooldown(anyInt())).thenReturn(5.0);
        when(((CooldownSkill) skill).isDelayedSkill()).thenReturn(delayed);
        return skill;
    }

    private final class TestInteraction extends SkillInteraction<Skill> {

        private int started;
        private int startedLevel;
        private int ticks;
        private int ended;
        private boolean running;
        private @Nullable InteractionResult handled;

        private TestInteraction(Skill skill, InteractionInput trigger) {
            super(skill, trigger, SkillInteractionUseTest.this.levels, SkillInteractionUseTest.this.costs);
        }

        @Override
        protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                          @NotNull InteractionContext context) {
            return handled;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
            started++;
            startedLevel = level;
            return running ? new InteractionResult.Running(10_000) : InteractionResult.Success.ADVANCE;
        }

        @Override
        protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
            ticks++;
            return new InteractionResult.Running(10_000);
        }

        @Override
        protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                           @NotNull InteractionResult result) {
            ended++;
        }
    }

    /** Answers the gates as if nothing impairs the player. */
    private static final class Unimpaired implements SkillUseGates.Conditions {

        @Override
        public boolean slowed(Player player) {
            return false;
        }

        @Override
        public boolean levitating(Player player) {
            return false;
        }

        @Override
        public boolean inLiquid(Player player) {
            return false;
        }

        @Override
        public boolean silenced(Player player) {
            return false;
        }

        @Override
        public boolean stunned(Player player) {
            return false;
        }
    }
}
