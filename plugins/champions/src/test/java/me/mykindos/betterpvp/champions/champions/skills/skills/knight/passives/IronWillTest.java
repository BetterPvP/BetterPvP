package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightOverrides;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.item.ItemRarity;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Iron Will (CLANS-305), the Knight's third-wave override of Fortitude: below 30% health each healing step heals twice
 * as much, only for the player with the crystal.
 */
@DisplayName("Iron Will")
class IronWillTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> worn = new HashMap<>();
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private HealablePlayer knight;
    private PlayerMock bob;
    private FortitudeInteraction fortitude;
    private AugmentSkillOverrides overrides;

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
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        // Heal on every call, so the test doesn't wait out the interval
        config.set("skills.knight.fortitude.healInterval", 0.0);
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final Fortitude skill = new Fortitude(champions, manager);
        skill.loadConfig();
        fortitude = new FortitudeInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class),
                InteractionRuns.state(), effects, mock(ClientManager.class, RETURNS_DEEP_STUBS));
        overrides = new AugmentSkillOverrides(
                (player, s) -> AugmentContext.of(worn.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(fortitude)),
                List.of(KnightOverrides.ironWill(fortitude)));
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is an Epic that wraps Alice's Fortitude with its own healer: below 30%, ×2; Bob keeps Fortitude")
    void onlyForTheHolder() {
        assertEquals(ItemRarity.EPIC, catalogue.get("iron-will").rarity(1));
        worn.put(knight.getUniqueId(), List.of(tier()));

        final IronWillInteraction ironWill = assertInstanceOf(IronWillInteraction.class,
                overrides.override(knight, fortitude.getSkill(), SkillType.PASSIVE_B, fortitude));
        assertSame(fortitude, ironWill.getBase());
        assertEquals(0.30, ironWill.getThreshold(), 1e-9);
        assertEquals(2, ironWill.getMultiplier(), 1e-9);
        assertEquals(1, ironWill.getBackground().size());
        assertNotSame(fortitude.getBackground().getFirst(), ironWill.getBackground().getFirst());
        assertNull(overrides.override(bob, fortitude.getSkill(), SkillType.PASSIVE_B, fortitude));
    }

    @Test
    @DisplayName("each step heals double below 30% of max health, and the normal step at or above it")
    void doublesBelowThreshold() {
        worn.put(knight.getUniqueId(), List.of(tier()));
        final IronWillInteraction ironWill = (IronWillInteraction) overrides.override(knight, fortitude.getSkill(),
                SkillType.PASSIVE_B, fortitude);

        knight.setHealth(5); // 25% of 20
        assertEquals(2, ironWill.stepMultiplier(knight), 1e-9);
        knight.setHealth(6); // 30%
        assertEquals(1, ironWill.stepMultiplier(knight), 1e-9);
    }

    @Test
    @DisplayName("a hit of 5 taken at 4 health heals back in one doubled step of 5, then stops")
    void healsTwiceAsFast() throws InterruptedException {
        knight.setHealth(4);
        fortitude.onHit(knight, 1, hit(5.0));

        Thread.sleep(2);
        fortitude.heal(knight, 1, 2);
        assertEquals(9.0, knight.getHealth(), 1e-9);

        Thread.sleep(2);
        fortitude.heal(knight, 1, 2);
        assertEquals(9.0, knight.getHealth(), 1e-9, "the hit is healed back");
    }

    private DamageEvent hit(double damage) {
        return new DamageEvent(knight, bob, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), damage, "Melee");
    }

    private SkillAugmentTier tier() {
        return new SkillAugmentTier(catalogue.get("iron-will"), 1, mock(AugmentItemTypes.class));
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
