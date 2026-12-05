package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageTests;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Whiteout (CLANS-303): an enemy who stays in the crystal holder's Blizzard for 2 seconds is frozen (stunned) for 1
 * second. Stepping out of the snow starts the count again, and so does a freeze. Everyone else's Blizzard only slows.
 */
@DisplayName("Whiteout")
class WhiteoutTest {

    private final ChampionsManager manager = mock(ChampionsManager.class, Answers.RETURNS_DEEP_STUBS);
    private final EffectManager effects = mock(EffectManager.class);
    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final AtomicLong now = new AtomicLong();
    private final Vector direction = new Vector(0, 0, 1);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock mage;
    private PlayerMock enemy;
    private Blizzard blizzard;
    private BlizzardInteraction base;
    private WhiteoutInteraction whiteout;

    @BeforeEach
    void setUp() {
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        // The effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        mage = server.addPlayer("Mage");
        mage.teleport(new Location(mage.getWorld(), 0, 64, 0));
        enemy = server.addPlayer("Enemy");
        enemy.teleport(new Location(mage.getWorld(), 0, 64, 5));

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        blizzard = new Blizzard(champions, manager);
        blizzard.loadConfig();
        base = new BlizzardInteraction(blizzard, levels, costs, mock(ChannelInterrupts.class),
                mock(EnergyService.class), effects, MageTests.projectiles(levels));
        whiteout = new WhiteoutInteraction(base, effects, 2, 1, now::get);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the crystal holder's Blizzard becomes Whiteout, at 2 s in the snow and a 1 s freeze; others keep Blizzard")
    void bindingOnlyForTheHolder() {
        final SkillAugment augment = AugmentCatalogue.all().stream()
                .filter(candidate -> candidate.getId().equals("whiteout")).findFirst().orElseThrow();
        final Map<UUID, List<SkillAugmentTier>> held = Map.of(mage.getUniqueId(),
                List.of(new SkillAugmentTier(augment, 1, mock(AugmentItemTypes.class))));
        final AugmentSkillOverrides overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(base)),
                List.of(MageOverrides.whiteout(base,
                        (own, exposure, freeze) -> new WhiteoutInteraction(own, effects, exposure, freeze))));

        final WhiteoutInteraction bound = assertInstanceOf(WhiteoutInteraction.class,
                overrides.override(mage, blizzard, SkillType.SWORD, base));
        assertSame(blizzard, bound.getSkill());
        assertEquals(2.0, bound.getExposure(), 1e-9);
        assertEquals(1.0, bound.getFreeze(), 1e-9);
        assertNull(overrides.override(enemy, blizzard, SkillType.SWORD, base));
    }

    @Test
    @DisplayName("2 seconds of snowballs freezes the enemy for 1 second, once, then the count starts again")
    void freezesAfterTwoSeconds() {
        for (long at = 0; at < 2000; at += 250) {
            catchAt(at);
        }
        verify(effects, never()).addEffect(eq(enemy), eq(mage), eq(EffectTypes.STUN), anyLong());

        catchAt(2000);
        verify(effects).addEffect(enemy, mage, EffectTypes.STUN, 1000L);

        // Still in the snow: the next freeze is 2 seconds after the last
        for (long at = 2250; at < 4250; at += 250) {
            catchAt(at);
        }
        verify(effects, times(1)).addEffect(eq(enemy), eq(mage), eq(EffectTypes.STUN), anyLong());
        catchAt(4250);
        verify(effects, times(2)).addEffect(eq(enemy), eq(mage), eq(EffectTypes.STUN), anyLong());
        // Blizzard's own slow still lands on every snowball
        verify(effects, times(18)).addEffect(eq(enemy), eq(mage), eq(EffectTypes.SLOWNESS), eq(3), anyLong());
    }

    @Test
    @DisplayName("stepping out of the snow for more than half a second starts the count again")
    void steppingOutResets() {
        catchAt(0);
        catchAt(1500);
        catchAt(1900);
        catchAt(2300);
        catchAt(2700);
        catchAt(3100);
        verify(effects, never()).addEffect(eq(enemy), eq(mage), eq(EffectTypes.STUN), anyLong());

        catchAt(3500);
        verify(effects).addEffect(enemy, mage, EffectTypes.STUN, 1000L);
    }

    @Test
    @DisplayName("without the crystal, Blizzard only slows, however long the enemy stays")
    void blizzardNeverFreezes() {
        for (int i = 0; i < 20; i++) {
            base.freeze(mage, enemy, 1, direction);
        }
        verify(effects, never()).addEffect(any(), any(), eq(EffectTypes.STUN), anyLong());
    }

    private void catchAt(long at) {
        now.set(at);
        whiteout.freeze(mage, enemy, 1, direction);
    }
}
