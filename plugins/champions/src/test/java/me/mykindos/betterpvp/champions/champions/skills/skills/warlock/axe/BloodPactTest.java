package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Blood Pact: the health Bloodshed sacrifices is also dealt as damage, at the tier's share, split evenly between the
 * enemies in its radius.
 */
@DisplayName("Blood Pact")
class BloodPactTest {

    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private ServerMock server;
    private PlayerMock warlock;
    private Location here;
    private BloodPactInteraction pact;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        warlock = server.addPlayer();
        here = new Location(warlock.getWorld(), 0, 64, 0);
        // Nearby searches only look in loaded chunks
        warlock.getWorld().loadChunk(0, 0);
        warlock.getWorld().loadChunk(1, 0);
        warlock.teleport(here);
        // Without clans every nearby entity is whatever was asked for, so everyone here is an enemy
        server.getPluginManager().registerEvent(FetchNearbyEntityEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((FetchNearbyEntityEvent<?>) event).getEntities()
                        .forEach(entry -> entry.setValue(EntityProperty.ENEMY)),
                MockBukkit.createMockPlugin());

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Bloodshed bloodshed = new Bloodshed(champions, mock(ChampionsManager.class));
        bloodshed.loadConfig();
        final BloodshedInteraction base = mock(BloodshedInteraction.class);
        when(base.getSkill()).thenReturn(bloodshed);
        pact = new BloodPactInteraction(base, InteractionRuns.levels(1), mock(SkillCosts.class), damage, 0.5);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("8 health sacrificed at 50% deals 4, shared 2 each between two enemies in the radius")
    void splitsBetweenEnemies() {
        final Player first = enemy(2);
        final Player second = enemy(3);
        enemy(20);

        assertEquals(2.0, pact.pact(warlock, 1, 8.0), 1e-9);

        final ArgumentCaptor<DamageEvent> dealt = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage, times(2)).processDamageEvent(dealt.capture());
        final List<DamageEvent> events = dealt.getAllValues();
        assertTrue(events.stream().anyMatch(event -> event.getDamagee() == first));
        assertTrue(events.stream().anyMatch(event -> event.getDamagee() == second));
        events.forEach(event -> {
            assertEquals(warlock, event.getDamager());
            assertEquals(2.0, event.getDamage(), 1e-9);
        });
    }

    @Test
    @DisplayName("with no enemy in the radius nothing is dealt")
    void nobodyInReach() {
        enemy(20);

        assertEquals(0.0, pact.pact(warlock, 1, 8.0), 1e-9);
        verify(damage, never()).processDamageEvent(any());
    }

    private Player enemy(double x) {
        final PlayerMock player = server.addPlayer();
        player.teleport(here.clone().add(x, 0, 0));
        return player;
    }
}
