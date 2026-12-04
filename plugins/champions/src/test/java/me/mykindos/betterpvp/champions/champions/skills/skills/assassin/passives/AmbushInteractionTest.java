package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Ambush (CLANS-220) against Backstab: the same hit from an angle counts for the player with Ambush and not for one
 * with plain Backstab.
 */
@DisplayName("Ambush widens Backstab's arc")
class AmbushInteractionTest {

    private final Backstab skill = mock(Backstab.class);
    private ServerMock server;
    private PlayerMock damager;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        damager = server.addPlayer();
        when(skill.getName()).thenReturn("Backstab");
        when(skill.stat(any(), any(), anyDouble())).thenAnswer(call -> call.getArgument(2));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @ParameterizedTest(name = "a hit {0}° off the target's facing: Backstab {1}, Ambush I {2}, Ambush II {3}")
    @CsvSource({"30, true, true, true", "65, false, true, true", "80, false, false, true", "100, false, false, false"})
    void arcs(double angle, boolean backstab, boolean ambushOne, boolean ambushTwo) {
        final SkillLevelService levels = mock(SkillLevelService.class);
        final SkillCosts costs = mock(SkillCosts.class);
        check(new BackstabInteraction(skill, levels, costs), angle, backstab);
        check(new AmbushInteraction(skill, levels, costs, 135), angle, ambushOne);
        check(new AmbushInteraction(skill, levels, costs, 180), angle, ambushTwo);
    }

    private void check(BackstabInteraction interaction, double angle, boolean counts) {
        final Location facing = damager.getLocation().clone();
        facing.setYaw(0);
        facing.setPitch(0);
        damager.teleport(facing);

        final LivingEntity target = mock(LivingEntity.class);
        final Location targetLocation = facing.clone();
        targetLocation.setYaw((float) angle);
        when(target.getLocation()).thenAnswer(call -> targetLocation.clone());

        final DamageCause cause = mock(DamageCause.class);
        when(cause.getCategories()).thenReturn(List.of(DamageCauseCategory.MELEE));
        final DamageEvent event = mock(DamageEvent.class);
        when(event.getCause()).thenReturn(cause);
        when(event.getDamagee()).thenReturn(target);

        final InteractionContext context = new InteractionContext();
        context.set(InputMeta.DAMAGE_EVENT, event);
        interaction.start(damager, 1, context);

        if (counts) {
            verify(event).addModifier(any());
        } else {
            verify(event, never()).addModifier(any());
        }
    }
}
