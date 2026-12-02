package me.mykindos.betterpvp.champions.champions.skills.types;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A toggle skill switches on and off with each use, costs its start energy when switched on, and switches off when
 * the player dies or is silenced, stunned or lifted while it runs.
 */
@DisplayName("Toggle skills")
class ActiveToggleSkillTest {

    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock player;
    private TestToggle skill;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        player = server.addPlayer();
        skill = new TestToggle();
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("starting costs 10 energy at every level by default, and the cost can drop per level")
    void startCost() {
        assertEquals(10f, skill.getEnergyStartCost(1));
        assertEquals(10f, skill.getEnergyStartCost(4));

        config.set("skills.mage.testtoggle.energyStartCost", 20.0);
        config.set("skills.mage.testtoggle.energyStartCostDecreasePerLevel", 2.5);
        skill = new TestToggle();
        assertEquals(15f, skill.getEnergyStartCost(3));
    }

    @Test
    @DisplayName("each use switches it on, then off")
    void toggling() {
        skill.toggle(player, 1);
        assertTrue(skill.getActive().contains(player.getUniqueId()));
        assertEquals(1, skill.started);

        skill.toggle(player, 1);
        assertFalse(skill.getActive().contains(player.getUniqueId()));
        assertEquals(1, skill.started);
    }

    @Test
    @DisplayName("dying switches it off")
    void death() {
        skill.toggle(player, 1);

        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getPlayer()).thenReturn(player);
        skill.onDeath(death);

        assertFalse(skill.getActive().contains(player.getUniqueId()));
    }

    @Test
    @DisplayName("being silenced, stunned or lifted switches it off")
    void crowdControl() {
        assertSwitchedOffBy(EffectTypes.SILENCE);
        assertSwitchedOffBy(EffectTypes.STUN);
        assertSwitchedOffBy(EffectTypes.LEVITATION);
    }

    private void assertSwitchedOffBy(EffectType type) {
        skill.toggle(player, 1);
        skill.onCustomEffect(receive(type));
        assertFalse(skill.getActive().contains(player.getUniqueId()));
    }

    @Test
    @DisplayName("a skill allowed to run while silenced stays on")
    void allowedWhileSilenced() {
        config.set("skills.mage.testtoggle.canUseWhileSilenced", true);
        skill = new TestToggle();
        skill.toggle(player, 1);

        skill.onCustomEffect(receive(EffectTypes.SILENCE));

        assertTrue(skill.getActive().contains(player.getUniqueId()));
    }

    @Test
    @DisplayName("once the skill is unequipped, a silence leaves the toggle alone")
    void withoutTheSkill() {
        skill.toggle(player, 1);
        skill.equipped = false;

        skill.onCustomEffect(receive(EffectTypes.SILENCE));

        assertTrue(skill.getActive().contains(player.getUniqueId()));
    }

    private EffectReceiveEvent receive(EffectType type) {
        final Effect effect = mock(Effect.class);
        when(effect.getEffectType()).thenReturn(type);
        return new EffectReceiveEvent(player, effect);
    }

    private Champions champions() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        return champions;
    }

    private final class TestToggle extends ActiveToggleSkill {

        private int started;
        private boolean equipped = true;

        TestToggle() {
            super(champions(), mock(ChampionsManager.class));
        }

        @Override
        public boolean hasSkill(Player player) {
            return equipped;
        }

        @Override
        public boolean process(Player player) {
            return true;
        }

        @Override
        public void toggleActive(Player player) {
            started++;
        }

        @Override
        public String getName() {
            return "Test Toggle";
        }

        @Override
        public Component[] getDescription(int level) {
            return new Component[0];
        }

        @Override
        public Role getClassType() {
            return Role.MAGE;
        }

        @Override
        public SkillType getType() {
            return SkillType.PASSIVE_A;
        }
    }
}
