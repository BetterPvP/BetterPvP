package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The knight's two charge passives: out of combat they build a charge each time their cooldown allows, up to a cap,
 * and the next melee hit spends every charge at once. Swordsmanship adds them to a sword hit, Deflection takes them
 * off a hit received.
 */
@DisplayName("Knight charges")
class KnightChargesTest {

    private static final double HIT = 6.0;

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final Gamer gamer = mock(Gamer.class);
    private ServerMock server;
    private PlayerMock knight;
    private PlayerMock other;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        knight = server.addPlayer();
        other = server.addPlayer();
        when(manager.getClientManager()).thenReturn(clients);
        when(manager.getCooldowns()).thenReturn(cooldowns);
        when(cooldowns.use(any(Player.class), anyString(), anyDouble(), anyBoolean())).thenReturn(true);
        when(clients.search().online(knight).getGamer()).thenReturn(gamer);
        // Last hurt long ago, so the knight is out of combat
        when(gamer.getLastDamaged()).thenReturn(0L);
        final Client client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.getGamer().getPlayer()).thenReturn(knight);
        when(clients.getLoaded()).thenReturn(Set.of(client));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static Champions champions() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        return champions;
    }

    private static DamageEvent melee(Player damagee, Player damager) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
    }

    @Nested
    @DisplayName("Swordsmanship")
    class SwordsmanshipCharges {

        private Swordsmanship skill;
        private SwordsmanshipInteraction swordsmanship;

        @BeforeEach
        void setUp() {
            final ActorStateStore state = InteractionRuns.state();
            skill = new Swordsmanship(champions(), manager, state);
            skill.loadConfig();
            swordsmanship = new SwordsmanshipInteraction(skill, InteractionRuns.levels(2), mock(SkillCosts.class),
                    state, clients, cooldowns);
            knight.getInventory().setItemInMainHand(sword());
        }

        private static ItemStack sword() {
            final ItemStack sword = new ItemStack(Material.IRON_SWORD);
            sword.editPersistentDataContainer(pdc -> pdc.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY,
                    PersistentDataType.STRING, "core:standard_sword"));
            return sword;
        }

        @Test
        @DisplayName("holds one charge per level, and each adds a point of damage")
        void numbers() {
            assertEquals(2, skill.getMaxCharges(2));
            assertEquals(3.0, skill.getDamage(3, 2));
        }

        @Test
        @DisplayName("charges build up to the level and a sword hit spends them all")
        void chargesBuildAndAreSpent() {
            // The first pass starts tracking, then one charge a pass up to the cap
            swordsmanship.addCharge(knight, 2);
            assertEquals(1, skill.getChargeWait(knight).orElseThrow(), "no charge yet or left");
            for (int pass = 0; pass < 4; pass++) {
                swordsmanship.addCharge(knight, 2);
            }
            assertEquals(0, skill.getChargeWait(knight).orElseThrow());

            final DamageEvent hit = melee(other, knight);
            swordsmanship.strike(knight, 2, hit);
            assertEquals(HIT + 2.0, hit.getModifiedDamage(), 1e-9);
            assertEquals(1, skill.getChargeWait(knight).orElseThrow(), "no charge yet or left");

            final DamageEvent next = melee(other, knight);
            swordsmanship.strike(knight, 2, next);
            assertEquals(HIT, next.getModifiedDamage(), 1e-9);
        }

        @Test
        @DisplayName("no charge builds while its cooldown is running")
        void theCooldownGatesCharges() {
            when(cooldowns.use(any(Player.class), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
            for (int pass = 0; pass < 3; pass++) {
                swordsmanship.addCharge(knight, 2);
            }

            final DamageEvent hit = melee(other, knight);
            swordsmanship.strike(knight, 2, hit);
            assertEquals(HIT, hit.getModifiedDamage(), 1e-9);
        }

        @Test
        @DisplayName("no charge builds until 2.5 seconds after the knight was hurt (CLANS-235)")
        void outOfCombatIsInSeconds() {
            when(gamer.getLastDamaged()).thenReturn(System.currentTimeMillis() - 1000);
            for (int pass = 0; pass < 3; pass++) {
                swordsmanship.addCharge(knight, 2);
            }

            final DamageEvent hit = melee(other, knight);
            swordsmanship.strike(knight, 2, hit);
            assertEquals(HIT, hit.getModifiedDamage(), 1e-9);
        }

        @Test
        @DisplayName("another knight's running cooldown doesn't stop this one charging (CLANS-236)")
        void anotherCooldownDoesNotBlock() {
            final PlayerMock blocked = server.addPlayer();
            when(cooldowns.use(eq(blocked), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
            // The blocked knight goes first each pass
            for (int pass = 0; pass < 3; pass++) {
                swordsmanship.addCharge(blocked, 2);
                swordsmanship.addCharge(knight, 2);
            }

            final DamageEvent hit = melee(other, knight);
            swordsmanship.strike(knight, 2, hit);
            assertEquals(HIT + 2.0, hit.getModifiedDamage(), 1e-9);
        }

        @Test
        @DisplayName("a hit without a sword keeps the charges for later")
        void onlySwordHitsSpendCharges() {
            swordsmanship.addCharge(knight, 2);
            swordsmanship.addCharge(knight, 2);
            knight.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));

            final DamageEvent axeHit = melee(other, knight);
            swordsmanship.strike(knight, 2, axeHit);
            assertEquals(HIT, axeHit.getModifiedDamage(), 1e-9);

            knight.getInventory().setItemInMainHand(sword());
            final DamageEvent swordHit = melee(other, knight);
            swordsmanship.strike(knight, 2, swordHit);
            assertEquals(HIT + 1.0, swordHit.getModifiedDamage(), 1e-9);
        }
    }

    @Nested
    @DisplayName("Deflection")
    class DeflectionCharges {

        private Deflection skill;
        private DeflectionInteraction deflection;

        @BeforeEach
        void setUp() {
            final ActorStateStore state = InteractionRuns.state();
            skill = new Deflection(champions(), manager, state);
            skill.loadConfig();
            final SkillLevelService levels = mock(SkillLevelService.class);
            when(levels.getEffectiveLevel(eq(knight), any(Skill.class))).thenReturn(3);
            deflection = new DeflectionInteraction(skill, levels, mock(SkillCosts.class), state,
                    clients, cooldowns);
        }

        @Test
        @DisplayName("holds one charge at level 1 and one more each level")
        void numbers() {
            assertEquals(1, skill.getMaxCharges(1));
            assertEquals(3, skill.getMaxCharges(3));
            assertEquals(1.0, skill.getDamageReductionPerCharge(3));
        }

        @Test
        @DisplayName("charges build up to the cap and the next hit taken is reduced by all of them")
        void chargesReduceTheNextHit() {
            for (int pass = 0; pass < 6; pass++) {
                deflection.addCharge(knight, 3);
            }
            assertEquals(0, skill.getChargeWait(knight).orElseThrow());

            final DamageEvent hit = melee(knight, other);
            deflection.deflect(knight, 3, hit);
            assertEquals(HIT - 3.0, hit.getModifiedDamage(), 1e-9);
            assertEquals(1, skill.getChargeWait(knight).orElseThrow(), "no charge yet or left");

            final DamageEvent next = melee(knight, other);
            deflection.deflect(knight, 3, next);
            assertEquals(HIT, next.getModifiedDamage(), 1e-9);
        }

        @Test
        @DisplayName("no charge builds while the knight was hurt recently")
        void combatStopsCharging() {
            when(gamer.getLastDamaged()).thenReturn(System.currentTimeMillis());
            for (int pass = 0; pass < 4; pass++) {
                deflection.addCharge(knight, 3);
            }

            final DamageEvent hit = melee(knight, other);
            deflection.deflect(knight, 3, hit);
            assertEquals(HIT, hit.getModifiedDamage(), 1e-9);
        }

        @Test
        @DisplayName("each charge takes off the configured reduction per charge (CLANS-236)")
        void reductionPerChargeIsConfigured() {
            final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
            config.set("skills.knight.deflection.baseDamageReduction", 0.5);
            deflection = deflection(config);
            for (int pass = 0; pass < 6; pass++) {
                deflection.addCharge(knight, 3);
            }

            final DamageEvent hit = melee(knight, other);
            deflection.deflect(knight, 3, hit);
            assertEquals(HIT - 1.5, hit.getModifiedDamage(), 1e-9);
        }

        @Test
        @DisplayName("a fraction of a second out of combat is kept, not dropped")
        void outOfCombatKeepsFractions() {
            final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
            config.set("skills.knight.deflection.timeOutOfCombat", 2.5);
            deflection = deflection(config);
            when(gamer.getLastDamaged()).thenReturn(System.currentTimeMillis() - 2200);
            for (int pass = 0; pass < 3; pass++) {
                deflection.addCharge(knight, 3);
            }

            final DamageEvent hit = melee(knight, other);
            deflection.deflect(knight, 3, hit);
            assertEquals(HIT, hit.getModifiedDamage(), 1e-9);
        }

        @Test
        @DisplayName("another knight's running cooldown doesn't stop this one charging (CLANS-236)")
        void anotherCooldownDoesNotBlock() {
            when(cooldowns.use(eq(knight), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
            // The knight, whose cooldown is running, goes first each pass
            for (int pass = 0; pass < 6; pass++) {
                deflection.addCharge(knight, 3);
                deflection.addCharge(other, 3);
            }

            final DamageEvent hit = melee(other, knight);
            deflection.deflect(other, 3, hit);
            assertEquals(HIT - 3.0, hit.getModifiedDamage(), 1e-9);
        }

        private DeflectionInteraction deflection(ExtendedYamlConfiguration config) {
            final Champions champions = mock(Champions.class);
            when(champions.getConfig("skills/skills")).thenReturn(config);
            final ActorStateStore state = InteractionRuns.state();
            skill = new Deflection(champions, manager, state);
            skill.loadConfig();
            final SkillLevelService levels = mock(SkillLevelService.class);
            when(levels.getEffectiveLevel(eq(knight), any(Skill.class))).thenReturn(3);
            return new DeflectionInteraction(skill, levels, mock(SkillCosts.class), state,
                    clients, cooldowns);
        }

        @Test
        @DisplayName("a player without the skill builds nothing")
        void withoutTheSkillNothingBuilds() {
            final InteractionContext context = new InteractionContext();
            context.set(InputMeta.DAMAGE_EVENT, melee(other, knight));
            assertFalse(InteractionRuns.start(deflection, other, context).isSuccess());
        }
    }
}
