package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Longshot: an arrow that travels at least 24 blocks before it hits deals bonus damage.
 */
@DisplayName("Longshot")
class LongshotTest {

    private static final double ARROW = 6.0;

    private ServerMock server;
    private PlayerMock ranger;
    private PlayerMock target;
    private Location origin;
    private Longshot longshot;
    private boolean blockSkills;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        ranger = server.addPlayer();
        target = server.addPlayer();
        origin = new Location(ranger.getWorld(), 0, 64, 0);
        longshot = longshot(2);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("adds 3 at level 1 and 1.5 more each level, from 24 blocks at every level")
    void defaultNumbers() {
        assertEquals(3.0, longshot.getDamage(1));
        assertEquals(4.5, longshot.getDamage(2));
        assertEquals(24.0, longshot.getDistance(1));
        assertEquals(24.0, longshot.getDistance(3));
    }

    @Test
    @DisplayName("an arrow that hits 30 blocks from where it was shot deals 4.5 more at level 2")
    void farShotsDealMore() {
        final Arrow arrow = shoot();

        assertEquals(ARROW + 4.5, hitAt(arrow, 30), 1e-9);
    }

    @Test
    @DisplayName("an arrow that hits 10 blocks away deals its normal damage")
    void closeShotsDont() {
        final Arrow arrow = shoot();

        assertEquals(ARROW, hitAt(arrow, 10), 1e-9);
    }

    @Test
    @DisplayName("an arrow only counts once")
    void onlyOnce() {
        final Arrow arrow = shoot();
        hitAt(arrow, 30);

        assertEquals(ARROW, hitAt(arrow, 30), 1e-9);
    }

    @Test
    @DisplayName("an arrow shot while skills are blocked, or without the skill, gets nothing")
    void blockedOrUnskilledShotsDont() {
        server.getPluginManager().registerEvent(PlayerCanUseSkillEvent.class, mock(Listener.class),
                EventPriority.NORMAL, (listener, event) -> ((PlayerCanUseSkillEvent) event).setCancelled(blockSkills),
                MockBukkit.createMockPlugin());
        blockSkills = true;
        final Arrow blocked = shoot();
        assertEquals(ARROW, hitAt(blocked, 30), 1e-9);

        blockSkills = false;
        longshot = longshot(0);
        final Arrow unskilled = shoot();
        assertEquals(ARROW, hitAt(unskilled, 30), 1e-9);
    }

    private Arrow shoot() {
        final Arrow arrow = mock(Arrow.class);
        when(arrow.getLocation()).thenReturn(origin.clone());
        final EntityShootBowEvent shot = mock(EntityShootBowEvent.class);
        when(shot.getEntity()).thenReturn(ranger);
        when(shot.getProjectile()).thenReturn(arrow);
        longshot.onShoot(shot);
        return arrow;
    }

    private double hitAt(Arrow arrow, double distance) {
        target.teleport(origin.clone().add(distance, 0, 0));
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(arrow);
        final DamageEvent damage = new DamageEvent(target, ranger, arrow, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), ARROW);
        longshot.onDamage(damage);
        return damage.getModifiedDamage();
    }

    private Longshot longshot(int level) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Longshot skill = new Longshot(champions, mock(ChampionsManager.class)) {
            @Override
            protected int getLevel(Player player) {
                return level;
            }
        };
        skill.loadConfig();
        return skill;
    }
}
