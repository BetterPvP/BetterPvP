package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageOverrides;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Permafrost (CLANS-303): the crystal holder's Arctic Armour gives the enemies they hit Slowness one level higher
 * than the skill's own. Everyone else's Arctic Armour is unchanged.
 */
@DisplayName("Permafrost")
class PermafrostTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final EffectManager effects = mock(EffectManager.class);
    private final ArcticArmour skill = mock(ArcticArmour.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock mage;
    private PlayerMock enemy;
    private ArcticArmourInteraction base;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        mage = server.addPlayer("Mage");
        enemy = server.addPlayer("Enemy");
        when(skill.getName()).thenReturn("Arctic Armour");
        when(skill.getSlownessStrength()).thenReturn(1);
        when(skill.isActive(mage)).thenReturn(true);
        base = new ArcticArmourInteraction(skill, levels, mock(SkillCosts.class), mock(EnergyService.class), effects,
                mock(ToggleDrops.class), mock(WorldBlockHandler.class));
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the crystal holder's Arctic Armour becomes Permafrost, one level more; others keep Arctic Armour")
    void bindingOnlyForTheHolder() {
        final SkillAugment augment = AugmentCatalogue.all().stream()
                .filter(candidate -> candidate.getId().equals("permafrost")).findFirst().orElseThrow();
        final Map<UUID, List<SkillAugmentTier>> held = Map.of(mage.getUniqueId(),
                List.of(new SkillAugmentTier(augment, 1, mock(AugmentItemTypes.class))));
        final AugmentSkillOverrides overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(base)),
                List.of(MageOverrides.permafrost(base)));

        final PermafrostInteraction bound = assertInstanceOf(PermafrostInteraction.class,
                overrides.override(mage, skill, SkillType.PASSIVE_A, base));
        assertSame(skill, bound.getSkill());
        assertEquals(1, bound.getExtraLevels());
        assertNull(overrides.override(enemy, skill, SkillType.PASSIVE_A, base));
    }

    @Test
    @DisplayName("with Permafrost a melee hit gives Slowness II instead of Slowness I")
    void slowsOneLevelMore() {
        new PermafrostInteraction(base, 1).chill(mage, meleeHit());

        verify(effects).addEffect(enemy, mage, EffectTypes.SLOWNESS, 2, 1000L);
    }

    @Test
    @DisplayName("without it, the hit gives the skill's own Slowness I")
    void ownSlowness() {
        base.chill(mage, meleeHit());

        verify(effects).addEffect(enemy, mage, EffectTypes.SLOWNESS, 1, 1000L);
    }

    private DamageEvent meleeHit() {
        final DamageEvent event = mock(DamageEvent.class, Answers.RETURNS_DEEP_STUBS);
        when(event.isCancelled()).thenReturn(false);
        when(event.isDamageeLiving()).thenReturn(true);
        when(event.getLivingDamagee()).thenReturn(enemy);
        when(event.getCause().getCategories()).thenReturn(Set.of(DamageCauseCategory.MELEE));
        return event;
    }
}
