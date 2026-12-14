package me.mykindos.betterpvp.champions.champions.skills.types;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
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

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A charge skill fills from 0 to 1 at its level's rate per second while it ticks, can pause or be used, and ends when
 * the player loses the skill, dies, leaves, or is silenced, stunned or lifted, or when the skill calls it off.
 */
@DisplayName("Charge skills")
class ChargeSkillTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock player;
    private TestCharge skill;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        player = new ConnectedPlayer(server);
        server.addPlayer(player);
        skill = new TestCharge();
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("charges 40% a second at level 1 and 10% more each level")
    void defaultRates() {
        assertEquals(0.4, skill.getChargePerSecond(1), 1e-9);
        assertEquals(0.6, skill.getChargePerSecond(3), 1e-9);
    }

    @Test
    @DisplayName("a second of ticks at level 2 fills half the charge, and it never passes full")
    void ticksFill() {
        skill.activate(player, 2);

        tick(20);
        assertEquals(0.5f, skill.charge().getCharge(), 1e-5);

        tick(40);
        assertEquals(1.0f, skill.charge().getCharge(), 1e-5);
        assertEquals(60, skill.ticks);
    }

    @Test
    @DisplayName("a paused charge holds where it is")
    void pausing() {
        skill.activate(player, 2);
        tick(10);
        skill.behavior = ChargeSkill.TickBehavior.PAUSE;

        tick(20);

        assertEquals(0.25f, skill.charge().getCharge(), 1e-5);
    }

    @Test
    @DisplayName("using the charge passes it on once and ends the charge")
    void using() {
        skill.activate(player, 2);
        tick(10);
        skill.behavior = ChargeSkill.TickBehavior.USE;

        tick(3);

        assertEquals(1, skill.used.size());
        assertEquals(0.25f, skill.used.get(0), 1e-5);
        assertFalse(skill.isCharging());
    }

    @Test
    @DisplayName("losing the skill ends the charge")
    void losingTheSkill() {
        skill.activate(player, 2);
        skill.level = 0;

        tick(1);

        assertFalse(skill.isCharging());
        assertEquals(0, skill.ticks);
    }

    @Test
    @DisplayName("dying or leaving cancels the charge")
    void deathAndQuit() {
        skill.activate(player, 2);
        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getPlayer()).thenReturn(player);
        skill.onDeath(death);
        assertFalse(skill.isCharging());
        assertFalse(skill.active.contains(player.getUniqueId()));

        skill.activate(player, 2);
        skill.onQuit(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        assertFalse(skill.isCharging());
        assertEquals(2, skill.cancels);
    }

    @Test
    @DisplayName("being silenced, stunned or lifted cancels the charge, a slow doesn't")
    void crowdControl() {
        skill.activate(player, 2);
        skill.onCustomEffect(receive(EffectTypes.SLOWNESS));
        assertTrue(skill.isCharging());

        skill.onCustomEffect(receive(EffectTypes.SILENCE));
        assertFalse(skill.isCharging());

        skill.activate(player, 2);
        skill.onCustomEffect(receive(EffectTypes.STUN));
        assertFalse(skill.isCharging());

        skill.activate(player, 2);
        skill.onCustomEffect(receive(EffectTypes.LEVITATION));
        assertFalse(skill.isCharging());
    }

    @Test
    @DisplayName("a charge the skill calls off itself is cancelled once, and the others keep charging (CLANS-244)")
    void theSkillCallsItsOwnChargeOff() {
        final PlayerMock other = new ConnectedPlayer(server, "Other");
        server.addPlayer(other);
        skill.activate(player, 2);
        skill.activate(other, 2);
        skill.calledOff = player;

        assertDoesNotThrow(() -> tick(1));

        assertFalse(skill.isCharging());
        assertEquals(1, skill.cancels);
        // Only the player still charging ticked
        assertEquals(1, skill.ticks);
        assertTrue(skill.charging.containsKey(other));
    }

    private EffectReceiveEvent receive(EffectType type) {
        final Effect effect = mock(Effect.class);
        when(effect.getEffectType()).thenReturn(type);
        return new EffectReceiveEvent(player, effect);
    }

    private void tick(int ticks) {
        for (int i = 0; i < ticks; i++) {
            skill.updateCharge();
        }
    }

    private static Champions champions() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        return champions;
    }

    /** MockBukkit can't say whether a player is connected, and the charge loop asks. */
    static final class ConnectedPlayer extends PlayerMock {

        ConnectedPlayer(ServerMock server) {
            this(server, "Charger");
        }

        ConnectedPlayer(ServerMock server, String name) {
            super(server, name);
        }

        @Override
        public boolean isConnected() {
            return true;
        }
    }

    /** A charge skill whose level and tick behaviour the test sets, recording what reaches its hooks. */
    private final class TestCharge extends ChargeSkill {

        private int level = 2;
        private TickBehavior behavior = TickBehavior.TICK;
        private int ticks;
        private int cancels;
        private Player calledOff;
        private final List<Float> used = new ArrayList<>();

        TestCharge() {
            super(champions(), mock(ChampionsManager.class));
        }

        @Override
        boolean shouldCancelCharge(Player player, ChargeData chargeData, int level) {
            return player == calledOff;
        }

        ChargeData charge() {
            return charging.get(player);
        }

        boolean isCharging() {
            return charging.containsKey(player);
        }

        @Override
        protected int getLevel(Player player) {
            return level;
        }

        @Override
        public TickBehavior getTickBehavior(Player player, ChargeData chargeData, int level) {
            return behavior;
        }

        @Override
        public void onTick(Player player, ChargeData chargeData, int level) {
            ticks++;
        }

        @Override
        public boolean use(Player player, ChargeData chargeData, int level) {
            used.add(chargeData.getCharge());
            return true;
        }

        @Override
        public void onCancel(Player player) {
            cancels++;
        }

        @Override
        public String getName() {
            return "Test Charge";
        }

        @Override
        public Component[] getDescription(int level) {
            return new Component[0];
        }

        @Override
        public Role getClassType() {
            return Role.RANGER;
        }

        @Override
        public SkillType getType() {
            return SkillType.BOW;
        }
    }
}
