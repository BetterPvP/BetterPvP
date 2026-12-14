package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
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
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Fortitude: after a hit, the knight heals back the damage taken, up to a cap, 2.5 health each interval.
 */
@DisplayName("Fortitude")
class FortitudeTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private HealablePlayer knight;
    private FortitudeInteraction fortitude;
    private int level;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The anti-heal effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        when(manager.getClientManager()).thenReturn(mock(ClientManager.class, RETURNS_DEEP_STUBS));
        knight = new HealablePlayer(server);
        server.addPlayer(knight);
        // Heal every tick of the updater, so the test doesn't wait out the interval
        config.set("skills.knight.fortitude.healInterval", 0.0);
        fortitude = fortitude(2);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("heals back up to 7.5 at level 1 and 2.5 more each level, 2.5 every 1.5 seconds")
    void defaultNumbers() {
        final Fortitude defaults = defaults();
        assertEquals(7.5, defaults.getMaxHeal(1));
        assertEquals(10.0, defaults.getMaxHeal(2));
        assertEquals(2.5, defaults.getHealRate(2));
        assertEquals(1.5, defaults.getHealInterval(2));
    }

    @Test
    @DisplayName("a hit of 5 is healed back in two steps of 2.5, then it stops")
    void healsTheHitBack() throws InterruptedException {
        knight.setHealth(10);
        fortitude.onHit(knight, level, hit(5.0));

        healTicks(4);

        assertEquals(15.0, knight.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("a hit that isn't a multiple of 2.5 is healed back exactly, the last step healing only what is left (CLANS-254)")
    void healsNoMoreThanTheHit() throws InterruptedException {
        knight.setHealth(10);
        fortitude.onHit(knight, level, hit(6.0));

        healTicks(5);

        assertEquals(16.0, knight.getHealth(), 1e-9);

        knight.setHealth(10);
        fortitude.onHit(knight, level, hit(1.0));

        healTicks(3);

        assertEquals(11.0, knight.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("a hit bigger than the cap is only healed up to the cap")
    void capped() throws InterruptedException {
        knight.setHealth(5);
        fortitude.onHit(knight, level, hit(18.0));

        healTicks(8);

        assertEquals(15.0, knight.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("anti-heal stops the healing")
    void antiHeal() throws InterruptedException {
        when(effects.hasEffect(knight, EffectTypes.ANTI_HEAL)).thenReturn(true);
        knight.setHealth(10);
        fortitude.onHit(knight, level, hit(5.0));

        healTicks(4);

        assertEquals(10.0, knight.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("a knight without the skill heals nothing")
    void withoutTheSkill() throws InterruptedException {
        fortitude = fortitude(0);
        knight.setHealth(10);
        final InteractionContext context = new InteractionContext();
        context.set(InputMeta.DAMAGE_EVENT, hit(5.0));
        assertFalse(InteractionRuns.start(fortitude, knight, context).isSuccess());

        healTicks(4);

        assertEquals(10.0, knight.getHealth(), 1e-9);
    }

    private void healTicks(int ticks) throws InterruptedException {
        for (int i = 0; i < ticks; i++) {
            Thread.sleep(2);
            fortitude.heal(knight, level);
        }
    }

    private DamageEvent hit(double damage) {
        return new DamageEvent(knight, server.addPlayer(), null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), damage, "Melee");
    }

    private Fortitude defaults() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Fortitude skill = new Fortitude(champions, manager);
        skill.loadConfig();
        return skill;
    }

    private FortitudeInteraction fortitude(int level) {
        this.level = level;
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final Fortitude skill = new Fortitude(champions, manager);
        skill.loadConfig();
        return new FortitudeInteraction(skill, InteractionRuns.levels(level), mock(SkillCosts.class),
                InteractionRuns.state(), effects, mock(ClientManager.class, RETURNS_DEEP_STUBS));
    }

    /** MockBukkit can't heal a player, so this one heals the way a real one does. */
    private static final class HealablePlayer extends PlayerMock {

        HealablePlayer(ServerMock server) {
            super(server, "Knight");
        }

        @Override
        public void heal(double amount) {
            setHealth(Math.min(getMaxHealth(), getHealth() + amount));
        }
    }
}
