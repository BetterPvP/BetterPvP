package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Soul Bonds: while it runs, the healthiest player in the warlock's bond gives a quarter of the gap to the most
 * hurt, who receives 120% of it once the soul reaches them. Melee hits heal the warlock as well.
 */
@DisplayName("Soul Bonds")
class SoulBondsTest {

    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private HealablePlayer warlock;
    private PlayerMock ally;
    private SoulBonds bonds;

    @BeforeEach
    void setUp() {
        // The stat lookup is a real one with no modifiers, not a deep stub that would turn every stat into 0
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        // The silence effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        warlock = new HealablePlayer(server);
        server.addPlayer(warlock);
        final Location here = new Location(warlock.getWorld(), 0, 64, 0);
        // Nearby searches only look in loaded chunks
        warlock.getWorld().loadChunk(0, 0);
        warlock.teleport(here);
        ally = server.addPlayer();
        ally.teleport(here.clone().add(3, 0, 0));
        // Without clans every nearby entity is whatever was asked for, so everyone here is an ally
        server.getPluginManager().registerEvent(FetchNearbyEntityEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((FetchNearbyEntityEvent<?>) event).getEntities()
                        .forEach(entry -> entry.setValue(EntityProperty.FRIENDLY)),
                MockBukkit.createMockPlugin());
        when(manager.getEnergy().use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(true);
        bonds = bonds(2);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("bonds within 5 blocks at level 1 and a block more each level, moving a quarter of the gap at 120%")
    void defaultNumbers() {
        assertEquals(5.0, bonds.getRadius(1));
        assertEquals(6.0, bonds.getRadius(2));
        assertEquals(0.25, bonds.getHealMultiplier(2));
        assertEquals(1.2, bonds.getReceiveMultiplier(2));
        assertEquals(1.0, bonds.getHealOnHit(1));
        assertEquals(1.5, bonds.getHealOnHit(2));
    }

    @Test
    @DisplayName("a healthy warlock gives a hurt ally a quarter of the gap, and the ally gets 120% of it")
    void warlockGivesToAlly() {
        warlock.setHealth(20);
        ally.setHealth(10);

        assertTrue(bonds.onUpdate(warlock));
        assertEquals(17.5, warlock.getHealth(), 1e-9);
        assertEquals(10.0, ally.getHealth(), 1e-9);

        server.getScheduler().performTicks(40);
        assertEquals(13.0, ally.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("a healthy ally gives to a hurt warlock")
    void allyGivesToWarlock() {
        warlock.setHealth(10);
        ally.setHealth(20);

        bonds.onUpdate(warlock);
        server.getScheduler().performTicks(40);

        assertEquals(17.5, ally.getHealth(), 1e-9);
        assertEquals(13.0, warlock.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("a gap under 2 moves nothing, and the giver is never left on 2 or less")
    void limits() {
        warlock.setHealth(20);
        ally.setHealth(18.5);
        bonds.onUpdate(warlock);
        assertEquals(20.0, warlock.getHealth(), 1e-9);

        warlock.setHealth(2.4);
        ally.setHealth(0.3);
        bonds.onUpdate(warlock);
        assertEquals(2.4, warlock.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("the same ally isn't given to again straight away")
    void waitsBetweenGifts() {
        warlock.setHealth(20);
        ally.setHealth(10);

        bonds.onUpdate(warlock);
        bonds.onUpdate(warlock);

        assertEquals(17.5, warlock.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("it stops when the warlock runs out of energy or is silenced")
    void stops() {
        warlock.setHealth(20);
        ally.setHealth(10);

        when(manager.getEffects().hasEffect(warlock, EffectTypes.SILENCE)).thenReturn(true);
        assertFalse(bonds.onUpdate(warlock));

        when(manager.getEffects().hasEffect(warlock, EffectTypes.SILENCE)).thenReturn(false);
        when(manager.getEnergy().use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
        assertFalse(bonds.onUpdate(warlock));

        assertEquals(20.0, warlock.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("while it runs, each melee hit heals the warlock 1.5 at level 2")
    void healsOnHit() {
        warlock.setHealth(10);
        bonds.onMeleeHit(hit());
        assertEquals(10.0, warlock.getHealth(), 1e-9);

        bonds.toggle(warlock, 2);
        bonds.onMeleeHit(hit());
        assertEquals(11.5, warlock.getHealth(), 1e-9);
    }

    private DamageEvent hit() {
        return new DamageEvent(server.addPlayer(), warlock, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee");
    }

    private SoulBonds bonds(int level) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final SoulBonds skill = new SoulBonds(champions, manager) {
            @Override
            protected int getLevel(Player player) {
                return level;
            }
        };
        skill.loadConfig();
        return skill;
    }

    /** MockBukkit can't heal a player, so this one heals the way a real one does. */
    private static final class HealablePlayer extends PlayerMock {

        HealablePlayer(ServerMock server) {
            super(server, "Warlock");
        }

        @Override
        public void heal(double amount) {
            setHealth(Math.min(getMaxHealth(), getHealth() + amount));
        }
    }
}
