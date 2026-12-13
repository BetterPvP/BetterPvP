package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock assassin;
    private PlayerMock target;
    private Location here;
    private Sever sever;
    private boolean blockSkills;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The bleed effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        assassin = server.addPlayer();
        target = server.addPlayer();
        here = new Location(assassin.getWorld(), 0, 64, 0);
        assassin.teleport(here);
        target.teleport(here.clone().add(2, 0, 0));
        server.getPluginManager().registerEvent(PlayerUseSkillEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((PlayerUseSkillEvent) event).setCancelled(blockSkills),
                MockBukkit.createMockPlugin());
        sever = sever(2);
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
    @DisplayName("right clicking an enemy in reach makes them bleed for 2 seconds at level 2")
    void severs() {
        final PlayerInteractEntityEvent click = new PlayerInteractEntityEvent(assassin, target);
        sever.onEntityInteract(click);

        verify(effects).addEffect(eq(target), eq(assassin), any(), eq(1), eq(2000L));
        assertTrue(click.isCancelled());
    }

    @Test
    @DisplayName("an enemy more than 4 blocks away doesn't bleed")
    void outOfReach() {
        target.teleport(here.clone().add(6, 0, 0));

        sever.onEntityInteract(new PlayerInteractEntityEvent(assassin, target));

        verify(effects, never()).addEffect(any(LivingEntity.class), any(LivingEntity.class), any(), anyInt(), anyLong());
    }

    @Test
    @DisplayName("an enemy in creative doesn't bleed")
    void creative() {
        target.setGameMode(GameMode.CREATIVE);

        sever.onEntityInteract(new PlayerInteractEntityEvent(assassin, target));

        verify(effects, never()).addEffect(any(LivingEntity.class), any(LivingEntity.class), any(), anyInt(), anyLong());
    }

    @Test
    @DisplayName("nothing happens when skills are blocked, or without the skill")
    void blockedOrUnskilled() {
        blockSkills = true;
        sever.onEntityInteract(new PlayerInteractEntityEvent(assassin, target));

        blockSkills = false;
        sever = sever(0);
        sever.onEntityInteract(new PlayerInteractEntityEvent(assassin, target));

        verify(effects, never()).addEffect(any(LivingEntity.class), any(LivingEntity.class), any(), anyInt(), anyLong());
    }

    private Sever sever(int level) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Sever skill = new Sever(champions, manager) {
            @Override
            protected int getLevel(Player player) {
                return level;
            }

            @Override
            public boolean isHolding(Player player) {
                return true;
            }
        };
        skill.loadConfig();
        return skill;
    }
}
