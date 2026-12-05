package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Chain of Souls (CLANS-304): each pulse the bond feeds one more ally, the next most hurt after the first, from
 * whoever is healthiest by then.
 */
@DisplayName("Chain of Souls")
class ChainOfSoulsTest {

    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private final EnergyService energy = mock(EnergyService.class);
    private final ActorStateStore state = InteractionRuns.state();
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock warlock;
    private PlayerMock hurt;
    private PlayerMock lessHurt;
    private SoulBondsInteraction interaction;

    @BeforeEach
    void setUp() {
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        warlock = server.addPlayer("Warlock");
        final Location here = new Location(warlock.getWorld(), 0, 64, 0);
        warlock.getWorld().loadChunk(0, 0);
        warlock.teleport(here);
        hurt = server.addPlayer();
        hurt.teleport(here.clone().add(3, 0, 0));
        lessHurt = server.addPlayer();
        lessHurt.teleport(here.clone().add(4, 0, 0));
        // Without clans every nearby entity is whatever was asked for, so everyone here is an ally
        server.getPluginManager().registerEvent(FetchNearbyEntityEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((FetchNearbyEntityEvent<?>) event).getEntities()
                        .forEach(entry -> entry.setValue(EntityProperty.FRIENDLY)),
                MockBukkit.createMockPlugin());
        when(energy.use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(true);

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final SoulBonds bonds = new SoulBonds(champions, manager, state);
        bonds.loadConfig();
        interaction = new SoulBondsInteraction(bonds, InteractionRuns.levels(2), mock(SkillCosts.class),
                mock(Champions.class), energy, mock(EffectManager.class), state, mock(ToggleDrops.class));
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Soul Bonds feeds only the most hurt ally each pulse")
    void soulBondsFeedsOne() {
        warlock.setHealth(20);
        hurt.setHealth(10);
        lessHurt.setHealth(12);

        assertNull(interaction.bond(warlock, 2));
        assertEquals(17.5, warlock.getHealth(), 1e-9);
        assertEquals(3.0, interaction.stored(hurt), 1e-9);
        assertNull(interaction.stored(lessHurt));
    }

    @Test
    @DisplayName("with one extra link the next most hurt ally is fed as well, from the healthiest by then")
    void feedsTheNextMostHurt() {
        warlock.setHealth(20);
        hurt.setHealth(10);
        lessHurt.setHealth(12);

        assertNull(interaction.bond(warlock, 2, 2));
        // 2.5 of the 10 gap to the most hurt, then 1.375 of the 5.5 gap left to the next
        assertEquals(16.125, warlock.getHealth(), 1e-9);
        assertEquals(3.0, interaction.stored(hurt), 1e-9);
        assertEquals(1.65, interaction.stored(lessHurt), 1e-9);
    }

    @Test
    @DisplayName("nobody is fed twice in a pulse, and with only one hurt ally the extra link does nothing")
    void onlyOncePerPulse() {
        warlock.setHealth(20);
        hurt.setHealth(10);
        lessHurt.setHealth(20);

        interaction.bond(warlock, 2, 2);
        assertEquals(17.5, warlock.getHealth(), 1e-9);
        assertEquals(3.0, interaction.stored(hurt), 1e-9);
        assertNull(interaction.stored(lessHurt));
    }

    @Test
    @DisplayName("its bond pulse is its own; the melee healing is Soul Bonds'")
    void ownBond() {
        final ChainOfSoulsInteraction chain = new ChainOfSoulsInteraction(interaction, 1);
        assertEquals(2, chain.getLinks());
        assertEquals(2, chain.getBackground().size());
        assertNotSame(interaction.getBackground().getFirst(), chain.getBackground().getFirst());
        assertSame(interaction.getBackground().get(1), chain.getBackground().get(1));
    }
}
