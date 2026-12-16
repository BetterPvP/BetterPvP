package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Level Field: a player fighting outnumbered within 6 blocks, and 2 more each level, deals 1 more damage and takes 1 less for each enemy
 * more than their side has, up to 2 enemies at level 1 and one more each level. Mobs count as half an enemy.
 */
@DisplayName("Level Field")
class LevelFieldTest {

    private static final double HIT = 5.0;

    private final Set<Entity> allies = new HashSet<>();
    private ServerMock server;
    private PlayerMock fielder;
    private Location here;
    private LevelField field;
    private LevelFieldInteraction interaction;
    private int level;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        fielder = server.addPlayer();
        here = new Location(fielder.getWorld(), 0, 64, 0);
        // Nearby searches only look in loaded chunks
        fielder.getWorld().loadChunk(0, 0);
        fielder.getWorld().loadChunk(-1, 0);
        fielder.teleport(here);
        // Without clans every nearby entity is whatever was asked for, so the test decides who is on which side
        server.getPluginManager().registerEvent(FetchNearbyEntityEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((FetchNearbyEntityEvent<?>) event).getEntities().forEach(entry ->
                        entry.setValue(allies.contains(entry.get()) ? EntityProperty.FRIENDLY : EntityProperty.ENEMY)),
                MockBukkit.createMockPlugin());
        field = field(1);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("counts up to 2 enemies at level 1 and one more each level, 1 damage each way")
    void defaultNumbers() {
        assertEquals(2, field.getMaxEnemies(1));
        assertEquals(3, field.getMaxEnemies(2));
        assertEquals(1.0, field.getDamage(2));
        assertEquals(6.0, field.getRadius(1));
    }

    @Test
    @DisplayName("an even fight changes nothing")
    void evenFight() {
        final Player enemy = player(2);

        assertEquals(HIT, attack(enemy), 1e-9);
        assertEquals(HIT, defend(enemy), 1e-9);
    }

    @Test
    @DisplayName("three on one deals 2 more and takes 2 less")
    void outnumbered() {
        final Player enemy = player(2);
        player(3);
        player(4);

        assertEquals(HIT + 2, attack(enemy), 1e-9);
        assertEquals(HIT - 2, defend(enemy), 1e-9);
    }

    @Test
    @DisplayName("five on one is capped at 2 enemies at level 1 and 3 at level 2")
    void capped() {
        final Player enemy = player(2);
        player(3);
        player(4);
        player(-2);
        player(-3);

        assertEquals(HIT + 2, attack(enemy), 1e-9);

        field = field(2);
        assertEquals(HIT + 3, attack(enemy), 1e-9);
    }

    @Test
    @DisplayName("an ally standing with the player evens the count")
    void allies() {
        final Player enemy = player(2);
        player(3);
        player(4);
        allies.add(player(-2));

        assertEquals(HIT + 1, attack(enemy), 1e-9);
    }

    @Test
    @DisplayName("two mobs count as one enemy, and a lone mob as none")
    void mobsCountHalf() {
        final Player enemy = player(2);
        zombie(3);

        assertEquals(HIT, attack(enemy), 1e-9);

        zombie(4);
        assertEquals(HIT + 1, attack(enemy), 1e-9);
    }

    @Test
    @DisplayName("enemies further than 6 blocks away don't count")
    void outOfRange() {
        final Player enemy = player(2);
        player(10);
        player(-10);

        assertEquals(HIT, attack(enemy), 1e-9);
    }

    @Test
    @DisplayName("each level counts enemies 2 blocks further out, as the description and action bar show (CLANS-234)")
    void radiusGrowsWithLevel() {
        final Player enemy = player(2);
        player(7);
        player(-7);

        assertEquals(HIT, attack(enemy), 1e-9);

        field = field(2);
        assertEquals(8.0, field.getRadius(2));
        assertEquals(HIT + 2, attack(enemy), 1e-9);
        assertEquals(HIT - 2, defend(enemy), 1e-9);
    }

    @Test
    @DisplayName("a hit that isn't melee is unchanged")
    void onlyMelee() {
        final Player enemy = player(2);
        player(3);
        player(4);

        final DamageEvent arrow = new DamageEvent(fielder, enemy, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), HIT, "Arrow");
        interaction.defend(fielder, level, arrow);
        assertEquals(HIT, arrow.getModifiedDamage(), 1e-9);

        final DamageEvent shot = new DamageEvent(enemy, fielder, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), HIT, "Arrow");
        interaction.attack(fielder, level, shot);
        assertEquals(HIT, shot.getModifiedDamage(), 1e-9);
    }

    private double attack(LivingEntity enemy) {
        final DamageEvent hit = new DamageEvent(enemy, fielder, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
        interaction.attack(fielder, level, hit);
        return hit.getModifiedDamage();
    }

    private double defend(LivingEntity enemy) {
        final DamageEvent hit = new DamageEvent(fielder, enemy, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
        interaction.defend(fielder, level, hit);
        return hit.getModifiedDamage();
    }

    private Player player(double x) {
        final PlayerMock player = server.addPlayer();
        player.teleport(here.clone().add(x, 0, 0));
        return player;
    }

    private void zombie(double x) {
        here.getWorld().spawn(here.clone().add(x, 0, 0), Zombie.class);
    }

    private LevelField field(int level) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final LevelField skill = new LevelField(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        this.level = level;
        this.interaction = new LevelFieldInteraction(skill, mock(SkillLevelService.class), mock(SkillCosts.class));
        return skill;
    }
}
