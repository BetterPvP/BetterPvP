package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A passive deals its damage through the processor it was given: Thorns hits back a melee attacker.
 */
class ThornsDamageTest {

    private final DamageEventProcessor processor = mock(DamageEventProcessor.class);
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void thornsHitsTheAttackerBackThroughTheProcessor() throws InterruptedException {
        final PlayerMock knight = server.addPlayer();
        final PlayerMock attacker = server.addPlayer();
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("skills.knight.thorns.internalCooldown", 0.0);
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final Thorns skill = new Thorns(champions, mock(ChampionsManager.class));
        final ThornsInteraction thorns = new ThornsInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class),
                processor, InteractionRuns.state());

        // The first hit only starts the attacker's cooldown, and a later one is answered once it has passed
        thorns.thorns(knight, 1, melee(knight, attacker));
        Thread.sleep(5);
        thorns.thorns(knight, 1, melee(knight, attacker));

        final ArgumentCaptor<DamageEvent> hit = ArgumentCaptor.forClass(DamageEvent.class);
        verify(processor).processDamageEvent(hit.capture());
        assertSame(attacker, hit.getValue().getDamagee());
        assertSame(knight, hit.getValue().getDamager());
        assertEquals(skill.getDamage(1), hit.getValue().getDamage());
    }

    private static DamageEvent melee(Player damagee, Player damager) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee");
    }
}
