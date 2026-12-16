package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.TestProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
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
 * Sharpshooter: each arrow in a row that lands adds damage to the next, up to a cap. A miss, getting hit, or going
 * too long without landing one starts the count again.
 */
@DisplayName("Sharpshooter")
class SharpshooterTest {

    private static final double ARROW = 6.0;

    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private ServerMock server;
    private PlayerMock ranger;
    private PlayerMock target;
    private Sharpshooter skill;
    private SharpshooterInteraction sharpshooter;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        ranger = server.addPlayer();
        target = server.addPlayer();
        sharpshooter = sharpshooter();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("adds 1.5 a hit at level 1 and half a point more each level, for up to 5 hits in a row")
    void defaultNumbers() {
        assertEquals(1.5, skill.getDamage(1));
        assertEquals(2.0, skill.getDamage(2));
        assertEquals(5, skill.getMaxConsecutiveHits(2));
        assertEquals(5.0, skill.getDuration(2));
    }

    @Test
    @DisplayName("the first arrow in a row deals its normal damage, each one after adds 2 more at level 2")
    void hitsInARowStack() {
        assertEquals(ARROW, land(), 1e-9);
        assertEquals(ARROW + 2.0, land(), 1e-9);
        assertEquals(ARROW + 4.0, land(), 1e-9);
    }

    @Test
    @DisplayName("the bonus stops growing after five hits in a row")
    void theBonusIsCapped() {
        for (int i = 0; i < 6; i++) {
            land();
        }

        assertEquals(ARROW + 10.0, land(), 1e-9);
    }

    @Test
    @DisplayName("a miss starts the count again")
    void aMissResets() {
        land();
        land();

        final ProjectileHitEvent miss = arrowLands(null);
        sharpshooter.landed(ranger, miss.getEntity(), null);

        assertEquals(ARROW, land(), 1e-9);
    }

    @Test
    @DisplayName("being hit starts the count again")
    void beingHitResets() {
        land();
        land();

        sharpshooter.struck(ranger);

        assertEquals(ARROW, land(), 1e-9);
    }

    @Test
    @DisplayName("the count ends once no arrow has landed for the duration")
    void theCountRunsOut() throws InterruptedException {
        config.set("skills.ranger.sharpshooter.duration", 0.0);
        sharpshooter = sharpshooter();
        land();
        land();

        Thread.sleep(5);
        sharpshooter.expire(ranger, 2, System.currentTimeMillis());

        assertEquals(ARROW, land(), 1e-9);
    }

    @Test
    @DisplayName("a streak is the ranger's own: another ranger's arrow gets no bonus from it")
    void theStreakIsTheRangers() {
        land();
        land();
        final PlayerMock other = server.addPlayer();
        final Arrow arrow = arrow();
        final DamageEvent damage = arrowDamage(arrow, other);
        sharpshooter.hit(other, 2, damage);

        assertEquals(ARROW, damage.getModifiedDamage(), 1e-9);
    }

    /** An arrow from the ranger lands on the target, and its damage is returned. */
    private double land() {
        final Arrow arrow = arrow();
        sharpshooter.landed(ranger, arrow, target);

        final DamageEvent damage = arrowDamage(arrow, ranger);
        sharpshooter.hit(ranger, 2, damage);
        return damage.getModifiedDamage();
    }

    private DamageEvent arrowDamage(Arrow arrow, PlayerMock shooter) {
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(arrow);
        return new DamageEvent(target, shooter, arrow, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), ARROW);
    }

    private ProjectileHitEvent arrowLands(Entity on) {
        final ProjectileHitEvent hit = mock(ProjectileHitEvent.class);
        final Arrow arrow = arrow();
        when(hit.getEntity()).thenReturn(arrow);
        when(hit.getHitEntity()).thenReturn(on);
        return hit;
    }

    private Arrow arrow() {
        final Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(ranger);
        return arrow;
    }

    private SharpshooterInteraction sharpshooter() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final ChampionsManager manager = mock(ChampionsManager.class);
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        skill = new Sharpshooter(champions, manager);
        skill.loadConfig();
        return new SharpshooterInteraction(skill, InteractionRuns.levels(2), mock(SkillCosts.class),
                TestProjectiles.of(InteractionRuns.levels(2)), InteractionRuns.state());
    }
}
