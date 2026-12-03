package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.combat.ChampionsCombatConfig;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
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
 * Farshot: the ranger's arrows deal 2 up close, rising with the square of the distance to the full damage at 40
 * blocks.
 */
@DisplayName("Farshot")
class FarshotTest {

    private static final double ARROW = 6.0;

    @SuppressWarnings("unchecked")
    private final TypedConfig<ChampionsCombatConfig> combat = mock(TypedConfig.class);
    private ServerMock server;
    private PlayerMock ranger;
    private PlayerMock target;
    private Location origin;
    private Farshot farshot;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        ranger = server.addPlayer();
        target = server.addPlayer();
        origin = new Location(ranger.getWorld(), 0, 64, 0);
        when(combat.get()).thenReturn(new ChampionsCombatConfig(false, 6.0, false, true, 1.5, 0.8));
        farshot = farshot(2);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("ranges from 2 to 11 at level 1 and 2 more each level, at full strength from 40 blocks")
    void defaultNumbers() {
        assertEquals(2.0, farshot.getMinDamage(2));
        assertEquals(11.0, farshot.getMaxDamage(1));
        assertEquals(13.0, farshot.getMaxDamage(2));
        assertEquals(40.0, farshot.getMaxDistance(2));
    }

    @Test
    @DisplayName("a point blank arrow deals 2, one from 20 blocks a quarter of the extra, and one past 40 the full 15")
    void damageGrowsWithDistance() {
        assertEquals(2.0, hitAt(shoot(), 0), 1e-9);
        assertEquals(2.0 + 13.0 / 4, hitAt(shoot(), 20), 1e-9);
        assertEquals(15.0, hitAt(shoot(), 60), 1e-9);
    }

    @Test
    @DisplayName("each arrow is only scaled once")
    void onlyOnce() {
        final Arrow arrow = shoot();
        hitAt(arrow, 40);

        assertEquals(ARROW, hitAt(arrow, 40), 1e-9);
    }

    @Test
    @DisplayName("a ranger without the skill keeps the normal arrow damage")
    void withoutTheSkill() {
        farshot = farshot(0);

        assertEquals(ARROW, hitAt(shoot(), 40), 1e-9);
    }

    private Arrow shoot() {
        final Arrow arrow = mock(Arrow.class);
        when(arrow.getLocation()).thenReturn(origin.clone());
        final EntityShootBowEvent shot = mock(EntityShootBowEvent.class);
        when(shot.getEntity()).thenReturn(ranger);
        when(shot.getProjectile()).thenReturn(arrow);
        farshot.onShoot(shot);
        return arrow;
    }

    private double hitAt(Arrow arrow, double distance) {
        target.teleport(origin.clone().add(distance, 0, 0));
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(arrow);
        final DamageEvent damage = new DamageEvent(target, ranger, arrow, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), ARROW);
        farshot.onDamage(damage);
        return damage.getDamage();
    }

    private Farshot farshot(int level) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Farshot skill = new Farshot(champions, mock(ChampionsManager.class), combat) {
            @Override
            protected int getLevel(Player player) {
                return level;
            }
        };
        skill.loadConfig();
        return skill;
    }
}
