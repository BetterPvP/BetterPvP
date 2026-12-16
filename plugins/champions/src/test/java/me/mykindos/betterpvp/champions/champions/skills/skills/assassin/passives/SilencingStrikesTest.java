package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Silencing Strikes: three melee hits on the same player, each within 0.8 seconds of the last, silence them.
 */
@DisplayName("Silencing Strikes")
class SilencingStrikesTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock assassin;
    private PlayerMock target;
    private SilencingStrikes strikes;
    private SilencingStrikesInteraction interaction;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The silence effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        assassin = server.addPlayer();
        target = server.addPlayer();
        strikes = strikes();
        interaction = interaction(2);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("takes 3 hits within 0.8 seconds, and silences for 0.8 seconds at level 1 and 0.4 more each level")
    void defaultNumbers() {
        assertEquals(3, strikes.getHitsNeeded(2));
        assertEquals(0.8, strikes.getTimeSpan(2));
        assertEquals(0.8, strikes.getDuration(1), 1e-9);
        assertEquals(1.2, strikes.getDuration(2), 1e-9);
    }

    @Test
    @DisplayName("the third hit silences the target for 1.2 seconds at level 2, and the count starts over")
    void thirdHitSilences() {
        strike(target);
        strike(target);
        verify(effects, never()).addEffect(any(LivingEntity.class), any(), anyLong());

        strike(target);
        verify(effects).addEffect(eq(target), any(), eq(1200L));

        strike(target);
        strike(target);
        verify(effects, times(1)).addEffect(any(LivingEntity.class), any(), anyLong());
    }

    @Test
    @DisplayName("hits are counted per target")
    void perTarget() {
        final PlayerMock other = server.addPlayer();
        strike(target);
        strike(other);
        strike(target);
        strike(other);

        verify(effects, never()).addEffect(any(LivingEntity.class), any(), anyLong());
    }

    @Test
    @DisplayName("a pause longer than the window starts the count over")
    void theWindowRunsOut() throws InterruptedException {
        config.set("skills.assassin.silencingstrikes.timeSpan", 0.0);
        strikes = strikes();
        interaction = interaction(2);
        strike(target);
        strike(target);

        Thread.sleep(2);
        strike(target);

        verify(effects, never()).addEffect(any(LivingEntity.class), any(), anyLong());
    }

    @Test
    @DisplayName("arrows, or an assassin without the skill, count nothing")
    void onlyMeleeWithTheSkill() {
        for (int i = 0; i < 3; i++) {
            interaction.strike(assassin, 2, new DamageEvent(target, assassin, null,
                    new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 4.0, "Arrow"));
        }
        interaction = interaction(0);
        for (int i = 0; i < 3; i++) {
            final InteractionContext hit = new InteractionContext();
            hit.set(InputMeta.DAMAGE_EVENT, melee(target));
            InteractionRuns.start(interaction, assassin, hit);
        }

        verify(effects, never()).addEffect(any(LivingEntity.class), any(), anyLong());
    }

    private void strike(Player damagee) {
        interaction.strike(assassin, 2, melee(damagee));
    }

    private DamageEvent melee(Player damagee) {
        return new DamageEvent(damagee, assassin, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee");
    }

    private SilencingStrikesInteraction interaction(int level) {
        return new SilencingStrikesInteraction(strikes, InteractionRuns.levels(level), mock(SkillCosts.class),
                effects, InteractionRuns.state());
    }

    private SilencingStrikes strikes() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final SilencingStrikes skill = new SilencingStrikes(champions, manager);
        skill.loadConfig();
        return skill;
    }
}
