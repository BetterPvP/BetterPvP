package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Hemorrhage (CLANS-304): Leech's tether runs one link further, each enemy it reached from the target chaining on to
 * the nearest untethered enemy within 4 blocks of it.
 */
@DisplayName("Hemorrhage")
class HemorrhageTest {

    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private final ActorStateStore state = InteractionRuns.state();
    private ServerMock server;
    private PlayerMock warlock;
    private Location here;
    private LeechInteraction leech;

    @BeforeEach
    void setUp() {
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        warlock = new HealablePlayer(server);
        server.addPlayer(warlock);
        here = new Location(warlock.getWorld(), 0, 64, 0);
        warlock.getWorld().loadChunk(0, 0);
        warlock.getWorld().loadChunk(-1, 0);
        warlock.teleport(here);
        // Without clans every nearby entity is whatever was asked for, so everyone here is an enemy
        server.getPluginManager().registerEvent(FetchNearbyEntityEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((FetchNearbyEntityEvent<?>) event).getEntities()
                        .forEach(entry -> entry.setValue(EntityProperty.ENEMY)),
                MockBukkit.createMockPlugin());
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Leech skill = new Leech(champions, manager, state);
        skill.loadConfig();
        leech = new LeechInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class), damage,
                mock(CooldownManager.class), mock(ClientManager.class, RETURNS_DEEP_STUBS), state);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an enemy beyond Leech's reach of the target, but within 4 blocks of a chained enemy, is chained too")
    void chainsOneFurther() {
        final Player target = player(2);
        final Player beside = player(5);
        final Player further = player(9); // 7 from the target, 4 from the enemy beside it

        final LivingEntity tethered = prepareAndHit(target);
        assertNotNull(tethered);
        assertEquals(1, leech.hemorrhage(warlock, tethered, 4));

        final List<DamageEvent> drained = drained(3);
        assertTrue(drained.stream().anyMatch(event -> event.getDamagee() == target));
        assertTrue(drained.stream().anyMatch(event -> event.getDamagee() == beside));
        assertTrue(drained.stream().anyMatch(event -> event.getDamagee() == further));
    }

    @Test
    @DisplayName("Leech alone doesn't reach that far")
    void leechAloneStops() {
        player(2);
        player(5);
        player(9);
        prepareAndHit(server.getPlayer(1));

        drained(2);
    }

    @Test
    @DisplayName("an enemy more than 4 blocks from every chained enemy isn't chained, and nobody is chained twice")
    void range() {
        final Player target = player(2);
        player(5);
        player(10); // 5 from the enemy beside the target

        assertEquals(0, leech.hemorrhage(warlock, prepareAndHit(target), 4));
        drained(2);
    }

    @Test
    @DisplayName("its prepared hit is Hemorrhage's own; Leech's stays as it was")
    void ownHit() {
        final HemorrhageInteraction hemorrhage = new HemorrhageInteraction(leech, 4);
        assertEquals(1, hemorrhage.getBackground().size());
        assertNotSame(leech.getBackground().getFirst(), hemorrhage.getBackground().getFirst());
        assertEquals(1, leech.getBackground().size());
    }

    private LivingEntity prepareAndHit(Player target) {
        leech.start(warlock, 1, new InteractionContext());
        return leech.hit(warlock, 1, new DamageEvent(target, warlock, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee"));
    }

    private List<DamageEvent> drained(int links) {
        leech.dealDamage();
        final ArgumentCaptor<DamageEvent> drained = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage, times(links)).processDamageEvent(drained.capture());
        return drained.getAllValues();
    }

    private Player player(double x) {
        final PlayerMock player = server.addPlayer();
        player.teleport(here.clone().add(x, 0, 0));
        return player;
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
