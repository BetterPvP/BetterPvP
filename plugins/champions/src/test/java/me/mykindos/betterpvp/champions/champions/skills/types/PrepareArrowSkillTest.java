package me.mykindos.betterpvp.champions.champions.skills.types;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A prepared arrow skill is readied with a click and spent on the next arrow shot, which starts its cooldown. The
 * arrow carries the skill to the first living thing it hits, once.
 */
@DisplayName("Prepared arrow skills")
class PrepareArrowSkillTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private ServerMock server;
    private PlayerMock ranger;
    private PlayerMock target;
    private TestArrowSkill skill;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        ranger = server.addPlayer();
        target = server.addPlayer();
        when(manager.getCooldowns()).thenReturn(cooldowns);
        when(cooldowns.use(any(Player.class), anyString(), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(),
                any(Predicate.class))).thenReturn(true);
        config.set("skills.ranger.testarrow.cooldown", 12.0);
        config.set("skills.ranger.testarrow.cooldownDecreasePerLevel", 2.0);
        skill = new TestArrowSkill();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("preparing it once is enough, a second click while prepared is refused")
    void preparing() {
        assertTrue(skill.canUse(ranger));
        skill.activate(ranger, 2);

        assertTrue(skill.isPrepared(ranger));
        assertFalse(skill.canUse(ranger));
    }

    @Test
    @DisplayName("the next shot spends it and starts the level's cooldown, and its arrow hits once with the skill")
    @SuppressWarnings("unchecked")
    void theShotCarriesIt() {
        skill.activate(ranger, 2);
        final Arrow arrow = mock(Arrow.class);

        skill.onShoot(shot(arrow));
        skill.onHit(hit(arrow));
        skill.onHit(hit(arrow));

        verify(cooldowns).use(eq(ranger), eq("Test Arrow"), eq(10.0), anyBoolean(), eq(true), eq(true),
                any(Predicate.class));
        assertFalse(skill.isPrepared(ranger));
        assertEquals(1, skill.fired);
        assertEquals(List.of(target), skill.hits);
    }

    @Test
    @DisplayName("a shot while it is still cooling down leaves it prepared and the arrow plain")
    @SuppressWarnings("unchecked")
    void coolingDown() {
        when(cooldowns.use(any(Player.class), anyString(), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(),
                any(Predicate.class))).thenReturn(false);
        skill.activate(ranger, 2);
        final Arrow arrow = mock(Arrow.class);

        skill.onShoot(shot(arrow));
        skill.onHit(hit(arrow));

        assertTrue(skill.isPrepared(ranger));
        assertTrue(skill.hits.isEmpty());
    }

    @Test
    @DisplayName("a shot that wasn't prepared is a plain arrow")
    @SuppressWarnings("unchecked")
    void unprepared() {
        final Arrow arrow = mock(Arrow.class);

        skill.onShoot(shot(arrow));
        skill.onHit(hit(arrow));

        verify(cooldowns, never()).use(any(Player.class), anyString(), anyDouble(), anyBoolean(), anyBoolean(),
                anyBoolean(), any(Predicate.class));
        assertTrue(skill.hits.isEmpty());
    }

    @Test
    @DisplayName("losing the skill while prepared drops the preparation")
    void losingTheSkill() {
        skill.activate(ranger, 2);
        skill.level = 0;

        skill.onCheckCancel();

        assertFalse(skill.isPrepared(ranger));
    }

    private EntityShootBowEvent shot(Arrow arrow) {
        final EntityShootBowEvent shot = mock(EntityShootBowEvent.class);
        when(shot.getEntity()).thenReturn(ranger);
        when(shot.getProjectile()).thenReturn(arrow);
        return shot;
    }

    private DamageEvent hit(Arrow arrow) {
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(arrow);
        return new DamageEvent(target, ranger, arrow, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 6.0);
    }

    private Champions champions() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        return champions;
    }

    private final class TestArrowSkill extends PrepareArrowSkill {

        private int level = 2;
        private int fired;
        private final List<LivingEntity> hits = new ArrayList<>();

        TestArrowSkill() {
            super(champions(), manager);
        }

        @Override
        protected int getLevel(Player player) {
            return level;
        }

        @Override
        public boolean activate(Player player, int level) {
            active.add(player.getUniqueId());
            return true;
        }

        @Override
        public void onHit(Player damager, LivingEntity target, int level) {
            hits.add(target);
        }

        @Override
        public void onFire(Player shooter) {
            fired++;
        }

        @Override
        public void displayTrail(Location location) {
        }

        @Override
        public double getBaseCooldown(int level) {
            return cooldown - (level - 1) * cooldownDecreasePerLevel;
        }

        @Override
        public Action[] getActions() {
            return new Action[0];
        }

        @Override
        public String getName() {
            return "Test Arrow";
        }

        @Override
        public Component[] getDescription(int level) {
            return new Component[0];
        }

        @Override
        public Role getClassType() {
            return Role.RANGER;
        }

        @Override
        public SkillType getType() {
            return SkillType.BOW;
        }
    }
}
