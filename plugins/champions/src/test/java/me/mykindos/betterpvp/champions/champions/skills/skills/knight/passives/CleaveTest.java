package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cleave: an axe hit also strikes every other enemy within 3 blocks of the target, up to 5, for half the damage at
 * level 1 and a quarter more each level.
 */
@DisplayName("Cleave")
class CleaveTest {

    private static final double HIT = 8.0;

    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private ServerMock server;
    private PlayerMock knight;
    private PlayerMock target;
    private Location here;
    private Cleave cleave;
    private CleaveInteraction interaction;
    private int level;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        knight = server.addPlayer();
        here = new Location(knight.getWorld(), 0.5, 64, 0.5);
        // Nearby searches only look in loaded chunks
        knight.getWorld().loadChunk(0, 0);
        knight.teleport(here);
        knight.getInventory().setItemInMainHand(axe());
        target = player(1);
        // Without clans every nearby entity is whatever was asked for, so everyone here is an enemy
        server.getPluginManager().registerEvent(FetchNearbyEntityEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((FetchNearbyEntityEvent<?>) event).getEntities()
                        .forEach(entry -> entry.setValue(EntityProperty.ENEMY)),
                MockBukkit.createMockPlugin());
        cleave = cleave(1);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("reaches 3 blocks and 5 enemies, for half the damage at level 1 and a quarter more each level")
    void defaultNumbers() {
        assertEquals(3.0, cleave.getDistance(2));
        assertEquals(5, cleave.getMaxEnemiesHit(2));
        assertEquals(0.5, cleave.getPercentageOfDamage(1));
        assertEquals(0.75, cleave.getPercentageOfDamage(2));
    }

    @Test
    @DisplayName("an axe hit deals half its damage to each enemy beside the target at level 1, as a melee hit")
    void cleaves() {
        final Player first = player(2);
        final Player second = player(3);

        cleave(hit(target));

        final List<DamageEvent> cleaved = cleaved(2);
        assertTrue(cleaved.stream().anyMatch(event -> event.getDamagee() == first));
        assertTrue(cleaved.stream().anyMatch(event -> event.getDamagee() == second));
        cleaved.forEach(event -> {
            assertEquals(knight, event.getDamager());
            assertEquals(HIT / 2, event.getModifiedDamage(), 1e-9);
            assertTrue(event.hasReason("Cleave"));
        });
    }

    @Test
    @DisplayName("it deals three quarters at level 2, and the target isn't struck twice")
    void higherLevel() {
        player(2);
        cleave = cleave(2);

        cleave(hit(target));

        final List<DamageEvent> cleaved = cleaved(1);
        assertEquals(HIT * 0.75, cleaved.getFirst().getModifiedDamage(), 1e-9);
        assertFalse(cleaved.stream().anyMatch(event -> event.getDamagee() == target));
    }

    @Test
    @DisplayName("no more than 5 enemies are struck")
    void capped() {
        player(1.5);
        player(2);
        player(2.5);
        player(3);
        player(3.5);
        player(0.5);

        cleave(hit(target));

        cleaved(5);
    }

    @Test
    @DisplayName("an enemy further than 3 blocks from the target is spared")
    void outOfReach() {
        player(8);

        cleave(hit(target));

        verify(damage, never()).processDamageEvent(any());
    }

    @Test
    @DisplayName("nothing cleaves without an axe, from a skill, from a cleave, or without the skill")
    void onlyPlainAxeHits() {
        player(2);

        knight.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));
        cleave(hit(target));
        knight.getInventory().setItemInMainHand(axe());

        cleave(new DamageEvent(target, knight, null, new SkillDamageCause(cleave), HIT, "Skill"));
        cleave(new DamageEvent(target, knight, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Cleave"));

        level = 0;
        interaction = null;
        final InteractionContext context = new InteractionContext();
        context.set(InputMeta.DAMAGE_EVENT, hit(target));
        assertFalse(InteractionRuns.start(interaction(), knight, context).isSuccess(), "no skill, no cleave");

        verify(damage, never()).processDamageEvent(any());
    }

    private List<DamageEvent> cleaved(int enemies) {
        final ArgumentCaptor<DamageEvent> cleaved = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage, times(enemies)).processDamageEvent(cleaved.capture());
        return cleaved.getAllValues();
    }

    private DamageEvent hit(LivingEntity damagee) {
        return new DamageEvent(damagee, knight, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
    }

    private PlayerMock player(double x) {
        final PlayerMock player = server.addPlayer();
        player.teleport(here.clone().add(x, 0, 0));
        return player;
    }

    private static ItemStack axe() {
        final ItemStack item = new ItemStack(Material.IRON_AXE);
        item.editPersistentDataContainer(pdc -> pdc.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING,
                "betterpvp:standard_axe"));
        return item;
    }

    private Cleave cleave(int level) {
        this.level = level;
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Cleave skill = new Cleave(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        interaction = null;
        return skill;
    }

    private CleaveInteraction interaction() {
        if (interaction == null || interaction.getSkill() != cleave) {
            interaction = new CleaveInteraction(cleave, InteractionRuns.levels(level), mock(SkillCosts.class), damage);
        }
        return interaction;
    }

    /** The knight lands the hit, as the damage input hands it to the interaction. */
    private void cleave(DamageEvent hit) {
        interaction().cleave(knight, level, hit);
    }
}
