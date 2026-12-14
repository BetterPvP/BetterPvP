package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A sword skill deals its damage through the processor it was given: Slash hits whoever its swipe reaches. Melee hits
 * take time off its cooldown.
 */
class SlashDamageTest {

    private final DamageEventProcessor processor = mock(DamageEventProcessor.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private ServerMock server;
    private Slash slash;
    private SlashInteraction interaction;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager manager = mock(ChampionsManager.class, Answers.RETURNS_DEEP_STUBS);
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        slash = new Slash(champions, manager);
        slash.loadConfig();
        interaction = new SlashInteraction(slash, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(TeleportRules.class), processor, cooldowns);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void slashHitsItsTargetThroughTheProcessor() {
        final PlayerMock assassin = server.addPlayer();
        final PlayerMock target = server.addPlayer();

        interaction.hit(assassin, 1, target);

        final ArgumentCaptor<DamageEvent> hit = ArgumentCaptor.forClass(DamageEvent.class);
        verify(processor).processDamageEvent(hit.capture());
        assertSame(target, hit.getValue().getDamagee());
        assertSame(assassin, hit.getValue().getDamager());
        assertEquals(slash.getDamage(1), hit.getValue().getDamage());
    }

    @Test
    void meleeHitsTakeTimeOffTheCooldownAndArrowsDont() {
        final PlayerMock assassin = server.addPlayer();
        final PlayerMock target = server.addPlayer();

        interaction.rehone(assassin, 1, new DamageEvent(target, assassin, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 4.0, "Arrow"));
        verify(cooldowns, never()).reduceCooldown(any(), anyString(), anyDouble());

        interaction.rehone(assassin, 1, new DamageEvent(target, assassin, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee"));
        verify(cooldowns).reduceCooldown(assassin, "Slash", slash.getCooldownDecrease(1));
    }
}
