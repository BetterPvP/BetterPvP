package me.mykindos.betterpvp.champions.champions.skills.charges;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionUseEvent;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.listeners.TestSkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatFloors;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Sever;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentKind;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.OverrideStatModifier;
import me.mykindos.betterpvp.champions.item.augment.TestOverrideStats;
import me.mykindos.betterpvp.champions.item.augment.OverrideStats;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.Cooldown;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.ItemRarity;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CHARGES;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.OVERCHARGE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments.TWIN_EDGE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * Charges and cooldown hooks (CLANS-298), through the real {@link AugmentSkillOverrides}, stat lookup, use event and
 * {@link SkillCosts}, over a cooldown manager on a hand-driven clock: a charges augment gives the player who holds it
 * that many uses of a cooldown skill, one coming back each cooldown, and nobody else.
 */
@DisplayName("Skill charges and cooldown hooks")
class SkillChargesTest {

    private static final double COOLDOWN = 5;

    private final Skill sever = cooldownSkill(Sever.class, "Sever");
    private final Skill deflection = cooldownSkill(Deflection.class, "Deflection");
    private final SkillLevelService levels = mock(SkillLevelService.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final Map<String, double[]> running = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> sockets = new HashMap<>();
    private final SkillChainProvider chains = mock(SkillChainProvider.class);

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private SkillCharges charges;
    private SkillCooldowns hooks;
    private AugmentSkillOverrides overrides;
    private SkillStatService stats;
    private Base base;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer();
        bob = server.addPlayer();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onUse(SkillInteractionUseEvent event) {
                if (event.payCosts()) {
                    event.activate();
                }
            }
        }, MockBukkit.createMockPlugin());
        fakeCooldowns();
        when(levels.getEffectiveLevel(any(), any())).thenReturn(1);

        final OverrideStatModifier[] modifier = new OverrideStatModifier[1];
        stats = new SkillStatService(Set.of((player, skill, stat) -> modifier[0].getModification(player, skill, stat)),
                SkillStatFloors::defaults);
        final SkillCosts costs = TestSkillCosts.of(cooldowns, mock(EnergyService.class), stats);
        charges = new SkillCharges(costs, cooldowns, stats, levels, mock(ClientManager.class, RETURNS_DEEP_STUBS));
        hooks = new SkillCooldowns(cooldowns, charges, () -> chains);
        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(sockets.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(base)),
                List.of(ChargeOverrides.extraCharges(TWIN_EDGE, own -> new ChargesInteraction<>(own, charges)),
                        ChargeOverrides.raiseChargeCap(OVERCHARGE)));
        modifier[0] = TestOverrideStats.of(overrides);
        base = new Base(sever, costs);
        server.getPluginManager().registerEvents(charges, MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // MARK: Extra charges

    @Test
    @DisplayName("with a 2-charge crystal Alice uses the skill twice in a row, and gets a charge back each cooldown")
    void twoChargesEndToEnd() {
        sockets.put(alice.getUniqueId(), List.of(tier(TWIN_EDGE, 2)));
        final SkillInteractionBinding alices = overrides.override(alice, sever, SkillType.SWORD, base);
        assertInstanceOf(ChargesInteraction.class, alices);
        final SkillInteraction<?> chargesInteraction = (SkillInteraction<?>) alices;

        assertTrue(use(chargesInteraction, alice).isSuccess());
        assertTrue(charges.hasChargeLeft(alice, sever));
        sockets.remove(alice.getUniqueId());
        assertFalse(charges.hasChargeLeft(alice, sever), "the second charge goes with the crystal");
        sockets.put(alice.getUniqueId(), List.of(tier(TWIN_EDGE, 2)));
        assertTrue(use(chargesInteraction, alice).isSuccess(), "the second charge, though the cooldown runs");
        assertFalse(charges.hasChargeLeft(alice, sever));
        assertEquals(0, charges.getCharges(alice, sever));
        assertCooldownRefused(use(chargesInteraction, alice));
        assertEquals(2, base.started);

        elapse(COOLDOWN);
        assertEquals(1, charges.getCharges(alice, sever), "one charge back");
        assertTrue(cooldowns.hasCooldown(alice, "Sever"), "the next charge recharges at once");
        assertTrue(use(chargesInteraction, alice).isSuccess());

        elapse(COOLDOWN);
        elapse(COOLDOWN);
        assertEquals(2, charges.getCharges(alice, sever), "full again");
        assertFalse(cooldowns.hasCooldown(alice, "Sever"), "nothing left to recharge");
    }

    @Test
    @DisplayName("Bob, without the crystal, keeps one use per cooldown on the same skill")
    void onlyTheHolder() {
        sockets.put(alice.getUniqueId(), List.of(tier(TWIN_EDGE, 2)));
        assertNull(overrides.override(bob, sever, SkillType.SWORD, base));
        assertEquals(1, charges.getMaxCharges(bob, sever));
        assertEquals(2, charges.getMaxCharges(alice, sever));

        assertTrue(use(base, bob).isSuccess());
        assertCooldownRefused(use(base, bob));
    }

    @Test
    @DisplayName("charges come back in full on death")
    void deathRefills() {
        sockets.put(alice.getUniqueId(), List.of(tier(TWIN_EDGE, 2)));
        final SkillInteraction<?> chargesInteraction =
                (SkillInteraction<?>) overrides.override(alice, sever, SkillType.SWORD, base);
        use(chargesInteraction, alice);
        use(chargesInteraction, alice);

        alice.setHealth(0);
        running.clear(); // the skill's cooldown clears on death

        assertEquals(2, charges.getCharges(alice, sever));
    }

    // MARK: Charge cap

    @Test
    @DisplayName("a cap crystal raises the charges of a skill that has its own, for the holder, and keeps its behaviour")
    void raiseCap() {
        sockets.put(alice.getUniqueId(), List.of(tier(OVERCHARGE, 1)));
        final Base deflecting = new Base(deflection, mock(SkillCosts.class));

        assertSame(deflecting, overrides.override(alice, deflection, SkillType.PASSIVE_B, deflecting));
        assertEquals(4, stats.apply(alice, deflection, SkillStat.CHARGES, 3));
        assertEquals(3, stats.apply(bob, deflection, SkillStat.CHARGES, 3));
    }

    // MARK: Cooldown hooks

    @Test
    @DisplayName("a cooldown can be cut by seconds or by a share of the whole, never below nothing")
    void reduce() {
        use(base, alice);
        hooks.reduce(alice, sever, 1);
        assertEquals(4, remaining("Sever"), 1e-9);
        hooks.reduceByFraction(alice, sever, 0.5);
        assertEquals(1.5, remaining("Sever"), 1e-9, "half of the full 5 seconds");
        hooks.reduce(alice, sever, 10);
        assertFalse(cooldowns.hasCooldown(alice, "Sever"));
    }

    @Test
    @DisplayName("reset ends the cooldown and says it recharged; on a skill with charges it gives one back")
    void reset() {
        use(base, alice);
        assertTrue(hooks.reset(alice, sever));
        verify(cooldowns).removeCooldown(alice, "Sever", false);
        assertFalse(hooks.reset(alice, sever), "nothing to reset");

        sockets.put(alice.getUniqueId(), List.of(tier(TWIN_EDGE, 2)));
        final SkillInteraction<?> chargesInteraction =
                (SkillInteraction<?>) overrides.override(alice, sever, SkillType.SWORD, base);
        use(chargesInteraction, alice);
        use(chargesInteraction, alice);
        hooks.reset(alice, sever);
        charges.recharge();
        assertEquals(1, charges.getCharges(alice, sever));
    }

    @Test
    @DisplayName("make ready, on the skill in a slot, refills charges to the most and resets the cooldown")
    void makeReadyBySlot() {
        when(chains.getSkillIn(alice, SkillType.SWORD)).thenReturn(sever);
        sockets.put(alice.getUniqueId(), List.of(tier(TWIN_EDGE, 2)));
        final SkillInteraction<?> chargesInteraction =
                (SkillInteraction<?>) overrides.override(alice, sever, SkillType.SWORD, base);
        use(chargesInteraction, alice);
        use(chargesInteraction, alice);

        hooks.makeReady(alice, SkillType.SWORD);

        assertEquals(2, charges.getCharges(alice, sever));
        assertFalse(cooldowns.hasCooldown(alice, "Sever"));
    }

    @Test
    @DisplayName("make ready refills a skill's own charges, such as Flash's")
    void makeReadyOwnCharges() {
        final SkillInteractionBinding own = mock(SkillInteractionBinding.class,
                withSettings().extraInterfaces(RefillableCharges.class));
        when(chains.getOwnBinding(sever)).thenReturn(own);

        hooks.makeReady(alice, sever);

        verify((RefillableCharges) own).refillCharges(alice);
    }

    // MARK: Helpers

    private InteractionResult use(SkillInteraction<?> interaction, Player player) {
        final InteractionActor actor = mock(InteractionActor.class);
        when(actor.getEntity()).thenReturn(player);
        final InteractionContext context = new InteractionContext();
        context.startExecution();
        context.set(InputMeta.FIRST_RUN, true);
        final InteractionResult result = interaction.execute(actor, context, null, null);
        interaction.then(actor, context, result, null, null);
        return result;
    }

    private static void assertCooldownRefused(InteractionResult result) {
        assertEquals(InteractionResult.FailReason.COOLDOWN, assertInstanceOf(InteractionResult.Fail.class, result).reason());
    }

    /** Runs the clock: cooldowns that run out clear, as the cooldown manager's tick does, then charges recharge. */
    private void elapse(double seconds) {
        running.values().forEach(left -> left[0] -= seconds);
        running.values().removeIf(left -> left[0] <= 1e-9);
        charges.recharge();
    }

    private double remaining(String name) {
        return running.get(alice.getUniqueId() + name)[0];
    }

    private void fakeCooldowns() {
        doAnswer(call -> {
            final String key = ((Player) call.getArgument(0)).getUniqueId() + call.getArgument(1, String.class);
            return running.putIfAbsent(key, new double[]{call.getArgument(2, Double.class)}) == null;
        }).when(cooldowns).use(any(), anyString(), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(), anyInt());
        doAnswer(call -> running.containsKey(key(call.getArgument(0), call.getArgument(1))))
                .when(cooldowns).hasCooldown(any(), anyString());
        doAnswer(call -> {
            final double[] left = running.get(key(call.getArgument(0), call.getArgument(1)));
            return left == null ? null
                    : new Cooldown(call.getArgument(1), COOLDOWN, System.currentTimeMillis() - (long) ((COOLDOWN - left[0]) * 1000), true, false);
        }).when(cooldowns).getAbilityRecharge(any(), anyString());
        doAnswer(call -> {
            final String key = key(call.getArgument(0), call.getArgument(1));
            final double[] left = running.get(key);
            if (left != null && (left[0] -= call.getArgument(2, Double.class)) <= 1e-9) {
                running.remove(key);
            }
            return null;
        }).when(cooldowns).reduceCooldown(any(), anyString(), anyDouble());
        doAnswer(call -> running.remove(key(call.getArgument(0), call.getArgument(1))))
                .when(cooldowns).removeCooldown(any(), anyString(), anyBoolean());
    }

    private static String key(Player player, String name) {
        return player.getUniqueId() + name;
    }

    /** Twin Edge gives a cooldown skill charges; Overcharge raises the cap of a skill that has its own. */
    private static SkillAugmentTier tier(AugmentId id, double charges) {
        final boolean cap = id.equals(OVERCHARGE);
        final SkillAugment augment = SkillAugment.builder(id, id.value(), AugmentKind.SKILL_OVERRIDE,
                        ItemRarity.LEGENDARY, 1)
                .skill(cap ? Role.KNIGHT : Role.ASSASSIN, cap ? Deflection.class : Sever.class,
                        cap ? SkillType.PASSIVE_B : SkillType.SWORD)
                .value(CHARGES, charges)
                .rewrites(cap ? (skill, own) -> true : ChargeOverrides::takesExtraCharges)
                .overrideStats(cap ? OverrideStats.flat(SkillStat.CHARGES, CHARGES) : ChargeOverrides.EXTRA_CHARGES)
                .rerollWeight(1).build();
        return new SkillAugmentTier(augment, 1, mock(AugmentItemTypes.class));
    }

    private static Skill cooldownSkill(Class<? extends Skill> type, String name) {
        final Skill skill = CooldownSkill.class.isAssignableFrom(type) ? mock(type)
                : mock(type, withSettings().extraInterfaces(CooldownSkill.class));
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(SkillType.SWORD);
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(skill.getDisplayName()).thenReturn(Component.text(name));
        when(((CooldownSkill) skill).getCooldown(anyInt())).thenReturn(COOLDOWN);
        when(((CooldownSkill) skill).showCooldownFinished()).thenReturn(true);
        return skill;
    }

    /** The skill's own behaviour: counts its starts. */
    private final class Base extends SkillInteraction<Skill> {

        private int started;

        private Base(Skill skill, SkillCosts costs) {
            super(skill, InteractionInputs.DROP_ITEM, SkillChargesTest.this.levels, costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            started++;
            return InteractionResult.Success.ADVANCE;
        }
    }
}
