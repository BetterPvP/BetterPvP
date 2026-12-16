package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightOverrides;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.util.Vector;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Bash (CLANS-305), the Knight's third-wave override of Shield Smash: an enemy the smash knocks into a wall is
 * stunned for 1s, only for the player with the crystal.
 */
@DisplayName("Bash")
class BashTest {

    /** Knocked along +z. */
    private static final Vector SOUTH = new Vector(0, 0, 1);

    private final EffectManager effects = mock(EffectManager.class, RETURNS_DEEP_STUBS);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private PlayerMock enemy;
    private World world;
    private ShieldSmash shieldSmash;
    private ShieldSmashInteraction shieldSmashBase;
    private AugmentSkillOverrides overrides;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        enemy = server.addPlayer("Enemy");
        world = alice.getWorld();
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        shieldSmash = new ShieldSmash(champions, mock(ChampionsManager.class));
        shieldSmash.loadConfig();
        shieldSmashBase = new ShieldSmashInteraction(shieldSmash, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(DamageEventProcessor.class), effects, mock(CooldownManager.class));
        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(shieldSmashBase)),
                List.of(KnightOverrides.bash(shieldSmashBase,
                (own, stun) -> new BashInteraction(own, champions, effects, stun))));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is a Legendary that wraps Alice's Shield Smash with a 1s stun; Bob keeps Shield Smash")
    void onlyForAlice() {
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("bash").rarity(1));
        final BashInteraction bash = bash();
        assertSame(shieldSmashBase, bash.getBase());
        assertEquals(1, bash.getStun(), 1e-9);
        assertNull(overrides.override(bob, shieldSmash, SkillType.AXE, shieldSmashBase));
    }

    @Test
    @DisplayName("an enemy stopped against a wall the way they were knocked is stunned for 1s, once")
    void wallStuns() {
        final BashInteraction bash = bash();
        enemy.teleport(new Location(world, 0.5, 120, 0.5));
        world.getBlockAt(0, 121, 1).setType(Material.STONE);
        final BashInteraction.Watch watch = bash.new Watch(alice, enemy, SOUTH);

        assertTrue(watch.step(), "the watch ends with the stun");
        verify(effects).addEffect(enemy, alice, EffectTypes.STUN, 1000L);
    }

    @Test
    @DisplayName("an enemy still flying past a wall ahead is not stunned until they stop")
    void movingIsNotStunned() {
        final BashInteraction bash = bash();
        enemy.teleport(new Location(world, 0.5, 120, -1.5));
        final BashInteraction.Watch watch = bash.new Watch(alice, enemy, SOUTH);
        enemy.teleport(new Location(world, 0.5, 120, 0.5));
        world.getBlockAt(0, 120, 1).setType(Material.STONE);

        assertFalse(watch.step(), "moved a block and a half this tick");
        verify(effects, never()).addEffect(any(), any(), eq(EffectTypes.STUN), anyLong());

        assertTrue(watch.step(), "then stopped against the wall");
        verify(effects).addEffect(enemy, alice, EffectTypes.STUN, 1000L);
    }

    @Test
    @DisplayName("in the open, or with the wall behind them, nobody is stunned and the watch ends after its window")
    void noWallNoStun() {
        final BashInteraction bash = bash();
        enemy.teleport(new Location(world, 0.5, 120, 0.5));
        world.getBlockAt(0, 120, -1).setType(Material.STONE); // behind, not the way they were knocked
        final BashInteraction.Watch watch = bash.new Watch(alice, enemy, SOUTH);

        for (int tick = 1; tick <= BashInteraction.WINDOW_TICKS; tick++) {
            assertFalse(watch.step(), "tick " + tick);
        }
        assertTrue(watch.step(), "the window has passed");
        verify(effects, never()).addEffect(any(), any(), eq(EffectTypes.STUN), anyLong());
    }

    private BashInteraction bash() {
        held.put(alice.getUniqueId(), List.of(new SkillAugmentTier(catalogue.get("bash"), 1,
                mock(AugmentItemTypes.class))));
        return assertInstanceOf(BashInteraction.class,
                overrides.override(alice, shieldSmash, SkillType.AXE, shieldSmashBase));
    }
}
