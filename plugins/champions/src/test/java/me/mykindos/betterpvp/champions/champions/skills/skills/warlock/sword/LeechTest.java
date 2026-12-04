package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.events.EffectClearEvent;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Leech: the prepared hit chains the target and up to 2 enemies within 6 blocks of it to the warlock. Each link
 * drains 2 health a second, and the warlock heals 2 for each. Links break when someone in them dies, leaves or is
 * cleansed.
 */
@DisplayName("Leech")
class LeechTest {

    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private HealablePlayer warlock;
    private Location here;
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final ActorStateStore state = InteractionRuns.state();
    private Leech skill;
    private LeechInteraction leech;

    @BeforeEach
    void setUp() {
        // The stat lookup is a real one with no modifiers, not a deep stub that would turn every stat into 0
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        warlock = new HealablePlayer(server);
        server.addPlayer(warlock);
        here = new Location(warlock.getWorld(), 0, 64, 0);
        // Nearby searches only look in loaded chunks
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
        skill = new Leech(champions, manager, state);
        skill.loadConfig();
        leech = leech(1);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("reaches 6 blocks at level 1 and half a block more each level, draining 2 from up to 2 more enemies")
    void defaultNumbers() {
        assertEquals(6.0, skill.getRange(1));
        assertEquals(6.5, skill.getRange(2));
        assertEquals(2.0, skill.getLeechedHealth(2));
        assertEquals(2, skill.getMaximumEnemies(2));
    }

    @Test
    @DisplayName("the prepared hit drains the target and an enemy beside it, 2 each a second, healing the warlock 4")
    void drains() {
        final Player target = player(2);
        final Player beside = player(5);
        warlock.setHealth(10);

        prepare();
        hit(hit(target));
        leech.dealDamage();

        final List<DamageEvent> drained = drained(2);
        assertTrue(drained.stream().anyMatch(event -> event.getDamagee() == target));
        assertTrue(drained.stream().anyMatch(event -> event.getDamagee() == beside));
        drained.forEach(event -> {
            assertEquals(warlock, event.getDamager());
            assertEquals(2.0, event.getModifiedDamage(), 1e-9);
        });
        assertEquals(14.0, warlock.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("no more than 2 enemies are chained beside the target")
    void capped() {
        final Player target = player(2);
        player(4);
        player(5);
        player(6);

        prepare();
        hit(hit(target));
        leech.dealDamage();

        drained(3);
    }

    @Test
    @DisplayName("only the prepared hit chains, and an enemy out of reach of the target isn't chained")
    void onlyThePreparedHit() {
        final Player target = player(2);
        player(20);

        hit(hit(target));
        leech.dealDamage();
        verify(damage, never()).processDamageEvent(any());

        prepare();
        hit(hit(target));
        hit(hit(target));
        leech.dealDamage();
        drained(1);
    }

    @Test
    @DisplayName("the hit starts the cooldown")
    void cooldown() {
        prepare();
        hit(hit(player(2)));

        verify(cooldowns, atLeast(1))
                .use(warlock, "Leech", skill.getCooldown(1), skill.showCooldownFinished());
    }

    @Test
    @DisplayName("the target dying breaks its links")
    void targetDies() {
        final Player target = player(2);
        player(5);
        chain(target);

        final EntityDeathEvent death = mock(EntityDeathEvent.class);
        when(death.getEntity()).thenReturn(target);
        leech.removeOnDeath(death);

        assertNothingDrained();
    }

    @Test
    @DisplayName("the warlock leaving breaks the chain")
    void warlockQuits() {
        final Player target = player(2);
        player(5);
        chain(target);

        final PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(warlock);
        leech.onQuit(quit);

        assertNothingDrained();
    }

    @Test
    @DisplayName("the warlock dying breaks the whole chain")
    void warlockDies() {
        final Player target = player(2);
        player(5);
        chain(target);

        warlock.setHealth(0);
        leech.chain();

        assertNothingDrained();
    }

    @Test
    @DisplayName("cleansing a chained player frees them")
    void cleansed() {
        final Player target = player(2);
        chain(target);

        leech.onEffectClear(new EffectClearEvent(target));

        assertNothingDrained();
    }

    @Test
    @DisplayName("a warlock without the skill chains nobody")
    void withoutTheSkill() {
        leech = leech(0);
        final InteractionContext context = new InteractionContext();
        assertFalse(InteractionRuns.start(leech, warlock, context).isSuccess());
        context.set(InputMeta.DAMAGE_EVENT, hit(player(2)));
        assertFalse(InteractionRuns.start(leech.getBackground().getFirst(), warlock, context).isSuccess());
        leech.dealDamage();

        verify(damage, never()).processDamageEvent(any());
    }

    private void prepare() {
        leech.start(warlock, 1, new InteractionContext());
    }

    private void hit(DamageEvent event) {
        leech.hit(warlock, 1, event);
    }

    private void chain(Player target) {
        prepare();
        hit(hit(target));
    }

    private void assertNothingDrained() {
        leech.onLeech();
        clearInvocations(damage);
        leech.dealDamage();
        verify(damage, never()).processDamageEvent(any());
    }

    private List<DamageEvent> drained(int links) {
        final ArgumentCaptor<DamageEvent> drained = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage, times(links)).processDamageEvent(drained.capture());
        return drained.getAllValues();
    }

    private DamageEvent hit(LivingEntity target) {
        return new DamageEvent(target, warlock, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee");
    }

    private Player player(double x) {
        final PlayerMock player = server.addPlayer();
        player.teleport(here.clone().add(x, 0, 0));
        return player;
    }

    private LeechInteraction leech(int level) {
        return new LeechInteraction(skill, InteractionRuns.levels(level), mock(SkillCosts.class), damage, cooldowns,
                mock(ClientManager.class, RETURNS_DEEP_STUBS), state);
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
