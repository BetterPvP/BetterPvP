package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import org.bukkit.Location;
import org.bukkit.World;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Brute's behaviour overrides (CLANS-228): Maelstrom rewrites Whirlwind Sword, Grappling Hook rewrites Flesh Hook,
 * only for the player holding the crystal, and swapping the crystal swaps the behaviour cleanly.
 */
@DisplayName("Brute behaviour overrides")
class BruteOverridesTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final EffectManager effects = mock(EffectManager.class, RETURNS_DEEP_STUBS);
    private final ChannelInterrupts interrupts = mock(ChannelInterrupts.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private WhirlwindSword whirlwindSword;
    private FleshHook fleshHook;
    private WhirlwindSwordInteraction whirlwindBase;
    private FleshHookInteraction fleshHookBase;
    private AugmentSkillOverrides overrides;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        whirlwindSword = new WhirlwindSword(champions, mock(ChampionsManager.class));
        whirlwindSword.loadConfig();
        fleshHook = new FleshHook(champions, mock(ChampionsManager.class), mock(RunningSkills.class));
        fleshHook.loadConfig();

        whirlwindBase = mock(WhirlwindSwordInteraction.class);
        when(whirlwindBase.getSkill()).thenReturn(whirlwindSword);
        fleshHookBase = new FleshHookInteraction(fleshHook, levels, costs, mock(ClientManager.class),
                mock(ThrowableHandler.class), mock(DamageEventProcessor.class), effects, interrupts);

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(whirlwindBase, fleshHookBase)),
                List.of(BruteOverrides.maelstrom(whirlwindBase, (own, channel, pulse, share) ->
                                new MaelstromInteraction(own, levels, costs, interrupts, effects,
                                        mock(ClientManager.class), channel, pulse, share)),
                        BruteOverrides.grapplingHook(fleshHookBase)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // MARK: Only the augmented player, clean switch-over

    @Test
    @DisplayName("Maelstrom replaces Alice's Whirlwind Sword with a 3 s channel pulsing every 0.5 s at 40%; Bob keeps Whirlwind Sword")
    void maelstromOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("maelstrom", 1)));

        final MaelstromInteraction maelstrom = assertInstanceOf(MaelstromInteraction.class,
                overrides.override(alice, whirlwindSword, SkillType.SWORD, whirlwindBase));
        assertSame(whirlwindSword, maelstrom.getSkill());
        assertEquals(3.0, maelstrom.getChannelSeconds(), 1e-9);
        assertEquals(0.5, maelstrom.getPulseSeconds(), 1e-9);
        assertEquals(0.4, maelstrom.getDamageShare(), 1e-9);
        assertEquals(60, maelstrom.channelTicks());
        assertEquals(10, maelstrom.pulseTicks());
        assertNull(overrides.override(bob, whirlwindSword, SkillType.SWORD, whirlwindBase));
    }

    @Test
    @DisplayName("Grappling Hook replaces Alice's Flesh Hook; Bob keeps Flesh Hook")
    void grapplingHookOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("grappling-hook", 1)));

        final GrapplingHookInteraction grapple = assertInstanceOf(GrapplingHookInteraction.class,
                overrides.override(alice, fleshHook, SkillType.SWORD, fleshHookBase));
        assertSame(fleshHook, grapple.getSkill());
        assertNull(overrides.override(bob, fleshHook, SkillType.SWORD, fleshHookBase));
    }

    @Test
    @DisplayName("each override only rewrites its own skill")
    void ownSkillOnly() {
        held.put(alice.getUniqueId(), List.of(tier("grappling-hook", 1)));
        assertNull(overrides.override(alice, whirlwindSword, SkillType.SWORD, whirlwindBase));
        held.put(alice.getUniqueId(), List.of(tier("maelstrom", 1)));
        assertNull(overrides.override(alice, fleshHook, SkillType.SWORD, fleshHookBase));
    }

    @Test
    @DisplayName("the same crystal keeps the same node; no crystal swaps back")
    void cleanSwitchOver() {
        held.put(alice.getUniqueId(), List.of(tier("maelstrom", 1)));
        final SkillInteractionBinding first = overrides.override(alice, whirlwindSword, SkillType.SWORD, whirlwindBase);
        assertSame(first, overrides.override(alice, whirlwindSword, SkillType.SWORD, whirlwindBase));

        held.put(alice.getUniqueId(), List.of(tier("grappling-hook", 1)));
        final SkillInteractionBinding grapple = overrides.override(alice, fleshHook, SkillType.SWORD, fleshHookBase);
        assertNotSame(first, grapple);

        held.remove(alice.getUniqueId());
        assertNull(overrides.override(alice, whirlwindSword, SkillType.SWORD, whirlwindBase),
                "without the crystal Alice is back on Whirlwind Sword");
        assertNull(overrides.override(alice, fleshHook, SkillType.SWORD, fleshHookBase),
                "without the crystal Alice is back on Flesh Hook");
    }

    // MARK: What each does

    @Test
    @DisplayName("a Maelstrom pulse pulls through Whirlwind Sword at 40% of its damage")
    void maelstromPulses() {
        held.put(alice.getUniqueId(), List.of(tier("maelstrom", 1)));
        final MaelstromInteraction maelstrom = (MaelstromInteraction) overrides.override(alice, whirlwindSword,
                SkillType.SWORD, whirlwindBase);

        maelstrom.pulse(alice, 1);

        verify(whirlwindBase).whirl(alice, 1, 0.4);
    }

    @Test
    @DisplayName("Grappling Hook pulls the brute toward what it hit, guarded from fall damage")
    void grapplePullsTheBrute() {
        held.put(alice.getUniqueId(), List.of(tier("grappling-hook", 1)));
        final GrapplingHookInteraction grapple = (GrapplingHookInteraction) overrides.override(alice, fleshHook,
                SkillType.SWORD, fleshHookBase);
        final World world = alice.getWorld();
        alice.teleport(new Location(world, 0.5, 100, 0.5));

        grapple.pull(alice, new Location(world, 0.5, 100, 10.5));

        assertTrue(alice.getVelocity().getZ() > 0, "pulled toward the hook");
        verify(effects).addEffect(eq(alice), eq(alice), eq(EffectTypes.NO_FALL), anyString(), anyInt(), anyLong(),
                anyBoolean(), anyBoolean(), any());
    }

    @Test
    @DisplayName("the pull grows with distance and is capped")
    void pullStrength() {
        assertEquals(0.6 + 5 * 0.12, GrapplingHookInteraction.pullStrength(5), 1e-9);
        assertTrue(GrapplingHookInteraction.pullStrength(4) < GrapplingHookInteraction.pullStrength(8));
        assertEquals(GrapplingHookInteraction.MAX_PULL, GrapplingHookInteraction.pullStrength(100), 1e-9);
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, items);
    }
}
