package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Barbed Arrows: an arrow marks whoever it hits, and the ranger's next melee hit on that target deals bonus damage and
 * slows it, once. A mark fades if it isn't spent in time.
 */
@DisplayName("Barbed Arrows")
class BarbedArrowsTest {

    private static final double MELEE = 4.0;

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock ranger;
    private PlayerMock target;
    private BarbedArrows skill;
    private BarbedArrowsInteraction barbed;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The slowness effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        ranger = server.addPlayer();
        target = server.addPlayer();
        barbed = barbed();
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("deals 1 bonus damage at level 1 and half a point more each level, with the defaults")
    void defaultNumbers() {
        assertEquals(1.0, skill.getDamage(1));
        assertEquals(1.5, skill.getDamage(2));
        assertEquals(4.0, skill.getDamageResetTime(2));
        assertEquals(1.5, skill.getSlowDuration(2));
    }

    @Test
    @DisplayName("a melee hit on a target an arrow marked deals the bonus and slows it")
    void theMarkedTargetTakesTheBonus() {
        barbed.hit(ranger, 2, arrowHit(target, ranger));

        final DamageEvent hit = melee(target, ranger);
        barbed.hit(ranger, 2, hit);

        assertEquals(MELEE + skill.getDamage(2), hit.getModifiedDamage(), 1e-9);
        // Slowness I. Its length isn't pinned: the 1.5 second default is cut to 1 second (CLANS-233)
        verify(effects).addEffect(eq(target), any(), eq(1), anyLong());
    }

    @Test
    @DisplayName("the mark is spent by the first hit")
    void theMarkIsSpentOnce() {
        barbed.hit(ranger, 2, arrowHit(target, ranger));
        barbed.hit(ranger, 2, melee(target, ranger));

        final DamageEvent second = melee(target, ranger);
        barbed.hit(ranger, 2, second);

        assertEquals(MELEE, second.getModifiedDamage(), 1e-9);
        verify(effects, times(1)).addEffect(any(), any(), anyInt(), anyLong());
    }

    @Test
    @DisplayName("a hit on someone else, or without an arrow first, adds nothing")
    void onlyTheMarkedTargetTakesIt() {
        final PlayerMock bystander = server.addPlayer();
        final DamageEvent unmarked = melee(target, ranger);
        barbed.hit(ranger, 2, unmarked);

        barbed.hit(ranger, 2, arrowHit(target, ranger));
        final DamageEvent other = melee(bystander, ranger);
        barbed.hit(ranger, 2, other);

        assertEquals(MELEE, unmarked.getModifiedDamage(), 1e-9);
        assertEquals(MELEE, other.getModifiedDamage(), 1e-9);
        verify(effects, never()).addEffect(any(), any(), anyInt(), anyLong());
    }

    @Test
    @DisplayName("a mark fades once its time is up")
    void aMarkFades() throws InterruptedException {
        config.set("skills.ranger.barbedarrows.damageResetTime", 0.0);
        barbed = barbed();
        barbed.hit(ranger, 2, arrowHit(target, ranger));

        Thread.sleep(5);
        barbed.expire(ranger, 2, System.currentTimeMillis());
        final DamageEvent hit = melee(target, ranger);
        barbed.hit(ranger, 2, hit);

        assertEquals(MELEE, hit.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("a mark is the ranger's own: another ranger's melee hit doesn't spend it")
    void aMarkIsTheRangersOwn() {
        final PlayerMock other = server.addPlayer();
        barbed.hit(ranger, 2, arrowHit(target, ranger));

        final DamageEvent hit = melee(target, other);
        barbed.hit(other, 2, hit);

        assertEquals(MELEE, hit.getModifiedDamage(), 1e-9);
        final DamageEvent own = melee(target, ranger);
        barbed.hit(ranger, 2, own);
        assertEquals(MELEE + skill.getDamage(2), own.getModifiedDamage(), 1e-9);
    }

    private BarbedArrowsInteraction barbed() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        skill = new BarbedArrows(champions, manager);
        skill.loadConfig();
        return new BarbedArrowsInteraction(skill, InteractionRuns.levels(2), mock(SkillCosts.class),
                mock(SkillProjectiles.class), effects, InteractionRuns.state());
    }

    private static DamageEvent arrowHit(Player damagee, Player shooter) {
        final Arrow arrow = mock(Arrow.class);
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(arrow);
        return new DamageEvent(damagee, shooter, arrow, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 6.0);
    }

    private static DamageEvent melee(Player damagee, Player damager) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), MELEE, "Melee");
    }
}
