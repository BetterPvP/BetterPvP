package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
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
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.GetEntityRelationshipEvent;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Knight's third wave on the sword (CLANS-305): Counterstrike makes the axe skill ready after a parry, Phalanx
 * guards the allies behind Defensive Stance, each only for the player with the crystal.
 */
@DisplayName("Knight third-wave sword overrides")
class KnightThirdWaveSwordOverridesTest {

    private static final double HIT = 10.0;

    private final SkillCooldowns cooldowns = mock(SkillCooldowns.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();
    private final Set<UUID> friends = new HashSet<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private Riposte riposte;
    private RiposteInteraction riposteBase;
    private DefensiveStance stanceSkill;
    private DefensiveStanceInteraction stanceBase;
    private AugmentSkillOverrides overrides;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        // Whoever the test names is friendly to Alice, as a clan would make them
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void relation(GetEntityRelationshipEvent event) {
                if (friends.contains(event.getTarget().getUniqueId())) {
                    event.setEntityProperty(EntityProperty.FRIENDLY);
                }
            }
        }, MockBukkit.createMockPlugin());

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager manager = mock(ChampionsManager.class);
        riposte = new Riposte(champions, manager);
        riposte.loadConfig();
        riposteBase = new RiposteInteraction(riposte, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(ChannelInterrupts.class), mock(ClientManager.class, RETURNS_DEEP_STUBS),
                mock(RunningSkills.class), InteractionRuns.state());
        stanceSkill = new DefensiveStance(champions, manager);
        stanceSkill.loadConfig();
        stanceBase = new DefensiveStanceInteraction(stanceSkill, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(ChannelInterrupts.class), mock(ClientManager.class, RETURNS_DEEP_STUBS),
                mock(EnergyService.class), mock(RunningSkills.class), mock(DamageEventProcessor.class));

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(riposteBase, stanceBase)),
                List.of(KnightOverrides.counterstrike(riposteBase, own -> new CounterstrikeInteraction(own, cooldowns)),
                        KnightOverrides.phalanx(stanceBase)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // MARK: Counterstrike

    @Test
    @DisplayName("Counterstrike is a Mythical that wraps Alice's Riposte; Bob keeps Riposte")
    void counterstrikeOnlyForAlice() {
        assertEquals(ItemRarity.MYTHICAL, catalogue.get("counterstrike").rarity(1));
        held.put(alice.getUniqueId(), List.of(tier("counterstrike")));

        final CounterstrikeInteraction counterstrike = assertInstanceOf(CounterstrikeInteraction.class,
                overrides.override(alice, riposte, SkillType.SWORD, riposteBase));
        assertSame(riposteBase, counterstrike.getBase());
        assertNull(overrides.override(bob, riposte, SkillType.SWORD, riposteBase));
    }

    @Test
    @DisplayName("a channel that ends in a parry makes the axe skill ready; one that fails does not")
    void counterstrikeReadiesTheAxeOnAParry() {
        held.put(alice.getUniqueId(), List.of(tier("counterstrike")));
        final CounterstrikeInteraction counterstrike = (CounterstrikeInteraction) overrides.override(alice, riposte,
                SkillType.SWORD, riposteBase);

        final InteractionContext failed = new InteractionContext();
        counterstrike.end(alice, 1, failed, InteractionResult.Success.ADVANCE);
        verify(cooldowns, never()).makeReady(alice, SkillType.AXE);

        final InteractionContext parried = new InteractionContext();
        parried.set(RiposteInteraction.PARRIED, true);
        counterstrike.end(alice, 1, parried, InteractionResult.Success.ADVANCE);
        verify(cooldowns).makeReady(alice, SkillType.AXE);
    }

    // MARK: Phalanx

    @Test
    @DisplayName("Phalanx is a Mythical that wraps Alice's Defensive Stance: 30% within 4 blocks; Bob keeps the stance")
    void phalanxOnlyForAlice() {
        assertEquals(ItemRarity.MYTHICAL, catalogue.get("phalanx").rarity(1));
        held.put(alice.getUniqueId(), List.of(tier("phalanx")));

        final PhalanxInteraction phalanx = assertInstanceOf(PhalanxInteraction.class,
                overrides.override(alice, stanceSkill, SkillType.SWORD, stanceBase));
        assertSame(stanceBase, phalanx.getBase());
        assertEquals(0.30, phalanx.getReduction(), 1e-9);
        assertEquals(4, phalanx.getRange(), 1e-9);
        assertNull(overrides.override(bob, stanceSkill, SkillType.SWORD, stanceBase));
    }

    @Test
    @DisplayName("while Alice holds the stance, an ally behind her takes 30% less; in front, too far, or an enemy does not")
    void phalanxGuardsTheAlliesBehind() {
        held.put(alice.getUniqueId(), List.of(tier("phalanx")));
        final PhalanxInteraction phalanx = (PhalanxInteraction) overrides.override(alice, stanceSkill,
                SkillType.SWORD, stanceBase);
        // Alice faces south, along +z
        alice.teleport(new Location(alice.getWorld(), 0.5, 64, 0.5, 0, 0));
        final PlayerMock behind = ally("Behind", 0.5, -2.5);
        final PlayerMock inFront = ally("InFront", 0.5, 3.5);
        final PlayerMock farBehind = ally("FarBehind", 0.5, -6.5);
        final PlayerMock enemy = server.addPlayer("Enemy");
        enemy.teleport(new Location(alice.getWorld(), 1.5, 64, -1.5));

        final InteractionContext channel = new InteractionContext();
        assertInstanceOf(InteractionResult.Running.class, phalanx.start(alice, 1, channel));
        assertTrue(stanceBase.guarding(alice));

        assertEquals(HIT * 0.7, hit(behind), 1e-9, "an ally behind is guarded");
        assertEquals(HIT, hit(inFront), 1e-9, "an ally in front is not");
        assertEquals(HIT, hit(farBehind), 1e-9, "an ally past the range is not");
        assertEquals(HIT, hit(enemy), 1e-9, "an enemy behind is not");
        assertEquals(HIT, hit(alice), 1e-9, "Alice herself is not");

        phalanx.end(alice, 1, channel, InteractionResult.Success.ADVANCE);
        assertFalse(stanceBase.guarding(alice));
        assertEquals(HIT, hit(behind), 1e-9, "the guard drops with the stance");
    }

    @Test
    @DisplayName("Bob's own Defensive Stance guards nobody")
    void plainStanceGuardsNobody() {
        stanceBase.start(bob, 1, new InteractionContext());
        assertFalse(stanceBase.guarding(bob));
    }

    private PlayerMock ally(String name, double x, double z) {
        final PlayerMock ally = server.addPlayer(name);
        ally.teleport(new Location(alice.getWorld(), x, 64, z));
        friends.add(ally.getUniqueId());
        return ally;
    }

    private double hit(Player damagee) {
        final DamageEvent event = new DamageEvent(damagee, bob, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
        stanceBase.onAllyDamaged(event);
        return event.getModifiedDamage();
    }

    private SkillAugmentTier tier(String id) {
        return new SkillAugmentTier(catalogue.get(id), 1, items);
    }
}
