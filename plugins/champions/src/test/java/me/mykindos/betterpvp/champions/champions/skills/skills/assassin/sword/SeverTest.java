package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Sever: right clicking an enemy within 4 blocks with the sword makes them bleed, for 1 second at level 1 and a
 * second more each level. Clicking nothing, someone out of reach, or someone in creative wastes it.
 */
@DisplayName("Sever")
class SeverTest {

    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock assassin;
    private PlayerMock target;
    private Location here;
    private Sever sever;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The bleed effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        assassin = server.addPlayer();
        target = server.addPlayer();
        here = new Location(assassin.getWorld(), 0, 64, 0);
        assassin.teleport(here);
        target.teleport(here.clone().add(2, 0, 0));
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        sever = new Sever(champions, mock(ChampionsManager.class));
        sever.loadConfig();
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("bleeds for 1 second at level 1 and a second more each level")
    void defaultNumbers() {
        assertEquals(1.0, sever.getDuration(1));
        assertEquals(2.0, sever.getDuration(2));
    }

    @Test
    @DisplayName("an enemy in reach bleeds for 2 seconds at level 2")
    void severs() {
        interaction(2).sever(assassin, 2, target);

        verify(effects).addEffect(eq(target), eq(assassin), any(), eq(1), eq(2000L));
    }

    @Test
    @DisplayName("an enemy more than 4 blocks away doesn't bleed")
    void outOfReach() {
        target.teleport(here.clone().add(6, 0, 0));

        interaction(2).sever(assassin, 2, target);

        verify(effects, never()).addEffect(any(LivingEntity.class), any(LivingEntity.class), any(), anyInt(), anyLong());
    }

    @Test
    @DisplayName("an enemy in creative doesn't bleed, and clicking nothing does nothing")
    void creativeOrNothing() {
        target.setGameMode(GameMode.CREATIVE);

        interaction(2).sever(assassin, 2, target);
        interaction(2).sever(assassin, 2, null);

        verify(effects, never()).addEffect(any(LivingEntity.class), any(LivingEntity.class), any(), anyInt(), anyLong());
    }

    @Test
    @DisplayName("an assassin without the skill can't use it")
    void unskilled() {
        final InteractionContext click = new InteractionContext();
        click.set(InputMeta.TARGET, target);

        final InteractionResult result = InteractionRuns.start(interaction(0), assassin, click);

        assertFalse(result.isSuccess());
        verify(effects, never()).addEffect(any(LivingEntity.class), any(LivingEntity.class), any(), anyInt(), anyLong());
    }

    @SuppressWarnings("unchecked")
    private SeverInteraction interaction(int level) {
        return new SeverInteraction(sever, InteractionRuns.levels(level), mock(SkillCosts.class), effects,
                InteractionRuns.state(), mock(InteractionExecutor.class), mock(ActiveInteractionTracker.class),
                (Provider<SkillChainProvider>) mock(Provider.class));
    }
}
