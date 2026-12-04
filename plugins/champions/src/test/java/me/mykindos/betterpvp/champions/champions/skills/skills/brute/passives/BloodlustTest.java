package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import org.bukkit.entity.Cow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Bloodlust: each kill heals the brute and adds a stack of Strength and Speed, up to three, for a few seconds.
 * Kills of animals, or of anything a player spawned, don't count.
 */
@DisplayName("Bloodlust")
class BloodlustTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final DamageLogManager logs = mock(DamageLogManager.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock brute;
    private Bloodlust bloodlust;
    private BloodlustInteraction interaction;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The strength and speed effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        when(manager.getClientManager()).thenReturn(mock(ClientManager.class, RETURNS_DEEP_STUBS));
        brute = new HealablePlayer(server);
        server.addPlayer(brute);
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        bloodlust = new Bloodlust(champions, manager);
        bloodlust.loadConfig();
        interaction = interaction(2);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("lasts 5 seconds at level 1 and a second more each level, heals 10 and stacks to 3")
    void defaultNumbers() {
        assertEquals(5.0, bloodlust.getDuration(1));
        assertEquals(6.0, bloodlust.getDuration(2));
        assertEquals(10.0, bloodlust.getHealth(2));
        assertEquals(3, bloodlust.getMaxStacks(2));
    }

    @Test
    @DisplayName("each kill adds a stack of Strength and Speed for the level's duration, up to three")
    void killsStack() {
        for (int kill = 0; kill < 4; kill++) {
            interaction.onDeath(death(server.addPlayer(), brute));
        }

        for (int stack = 1; stack <= 3; stack++) {
            verify(effects, times(stack == 3 ? 4 : 2)).addEffect(eq(brute), eq(brute), any(), eq("Bloodlust"),
                    eq(stack), eq(6000L), eq(true));
        }
        // Strength and Speed for every stack, and the fourth kill holds at three
        verify(effects, never()).addEffect(any(), any(), any(), anyString(), eq(4), anyLong(), anyBoolean());
    }

    @Test
    @DisplayName("a kill heals the brute by 10")
    void aKillHeals() {
        brute.setHealth(5);

        interaction.onDeath(death(server.addPlayer(), brute));

        assertEquals(15.0, brute.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("an animal, or a death nobody caused, gives nothing")
    void someDeathsDontCount() {
        final Cow cow = mock(Cow.class, RETURNS_DEEP_STUBS);
        interaction.onDeath(death(cow, brute));
        final EntityDeathEvent noKiller = mock(EntityDeathEvent.class);
        final PlayerMock fell = server.addPlayer();
        when(noKiller.getEntity()).thenReturn(fell);
        interaction.onDeath(noKiller);

        verify(effects, never()).addEffect(any(), any(), any(), anyString(), anyInt(), anyLong(), anyBoolean());
    }

    @Test
    @DisplayName("once the stacks run out the next kill starts again from one")
    void stacksExpire() throws InterruptedException {
        final Champions champions = mock(Champions.class);
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("skills.brute.bloodlust.baseDuration", 0.0);
        config.set("skills.brute.bloodlust.durationIncreasePerLevel", 0.0);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        bloodlust = new Bloodlust(champions, manager);
        bloodlust.loadConfig();
        interaction = interaction(1);
        interaction.onDeath(death(server.addPlayer(), brute));
        interaction.onDeath(death(server.addPlayer(), brute));

        Thread.sleep(5);
        interaction.expire(brute);
        interaction.onDeath(death(server.addPlayer(), brute));

        // Stack 1 twice for each effect: before and after the expiry
        verify(effects, times(4)).addEffect(eq(brute), eq(brute), any(), eq("Bloodlust"), eq(1), anyLong(),
                anyBoolean());
    }

    private BloodlustInteraction interaction(int level) {
        return new BloodlustInteraction(bloodlust, InteractionRuns.levels(level), mock(SkillCosts.class), logs, effects,
                mock(ClientManager.class, RETURNS_DEEP_STUBS), InteractionRuns.state());
    }

    /** MockBukkit can't heal a player, so this one heals the way a real one does. */
    private static final class HealablePlayer extends PlayerMock {

        HealablePlayer(ServerMock server) {
            super(server, "Brute");
        }

        @Override
        public void heal(double amount) {
            setHealth(Math.min(getMaxHealth(), getHealth() + amount));
        }
    }

    private EntityDeathEvent death(LivingEntity killed, Player killer) {
        final DamageLog log = mock(DamageLog.class);
        when(log.getDamager()).thenReturn(killer);
        when(logs.getLastDamager(killed)).thenReturn(log);
        final EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(killed);
        return event;
    }
}
