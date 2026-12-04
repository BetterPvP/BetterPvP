package me.mykindos.betterpvp.champions.champions.roles.listeners.roleeffects;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareSkill;
import me.mykindos.betterpvp.champions.combat.RoleBowService;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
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

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The assassin's class rules: their melee hits deal no knockback, they can't be knocked back while slowed, and when
 * the server says so, their bow only fires with a bow skill prepared.
 */
@DisplayName("Assassin class rules")
class AssassinListenerTest {

    private final RoleManager roles = mock(RoleManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final CombatFeaturesService features = mock(CombatFeaturesService.class);
    private final ChampionsSkillManager skills = mock(ChampionsSkillManager.class);
    private final RoleBowService bows = mock(RoleBowService.class);
    private final PrepareSkill bowSkill = mock(PrepareSkill.class);
    private final PreparedArrows preparedArrows = mock(PreparedArrows.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock assassin;
    private PlayerMock knight;
    private AssassinListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The slowness effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        assassin = server.addPlayer();
        knight = server.addPlayer();
        when(roles.hasRole(assassin, Role.ASSASSIN)).thenReturn(true);
        when(features.isActive(any())).thenReturn(true);
        when(bowSkill.getType()).thenReturn(SkillType.BOW);
        when(skills.getObjects()).thenReturn(Map.<String, Skill>of("Bow Skill", bowSkill));
        listener = listener(new ExtendedYamlConfiguration());
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an assassin's melee hit deals no knockback, a knight's does")
    void meleeDealsNoKnockback() {
        final DamageEvent byAssassin = melee(knight, assassin);
        listener.onAssassinKnockback(byAssassin);
        final DamageEvent byKnight = melee(assassin, knight);
        listener.onAssassinKnockback(byKnight);

        assertFalse(byAssassin.isKnockback());
        assertTrue(byKnight.isKnockback());
    }

    @Test
    @DisplayName("an assassin isn't knocked back while slowed")
    void slowedAssassinsHoldGround() {
        when(effects.hasEffect(assassin, EffectTypes.SLOWNESS)).thenReturn(true);

        final DamageEvent hit = melee(assassin, knight);
        listener.onAssassinKnockback(hit);

        assertFalse(hit.isKnockback());
    }

    @Test
    @DisplayName("an assassin with combat features off, or an arrow, keeps the knockback")
    void onlyActiveMelee() {
        final DamageEvent arrow = new DamageEvent(knight, assassin, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 4.0, "Arrow");
        listener.onAssassinKnockback(arrow);
        when(features.isActive(assassin)).thenReturn(false);
        final DamageEvent inactive = melee(knight, assassin);
        listener.onAssassinKnockback(inactive);

        assertTrue(arrow.isKnockback());
        assertTrue(inactive.isKnockback());
    }

    @Test
    @DisplayName("both knockback rules can be switched off")
    void rulesCanBeOff() {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("class.assassin.melee-deals-no-knockback.enabled", false);
        config.set("class.assassin.no-knockback-received-when-slowed.enabled", false);
        listener = listener(config);
        when(effects.hasEffect(assassin, EffectTypes.SLOWNESS)).thenReturn(true);

        final DamageEvent dealt = melee(knight, assassin);
        listener.onAssassinKnockback(dealt);
        final DamageEvent taken = melee(assassin, knight);
        listener.onAssassinKnockback(taken);

        assertTrue(dealt.isKnockback());
        assertTrue(taken.isKnockback());
    }

    @Test
    @DisplayName("with prepared-only bows, an assassin's shot is cancelled unless a bow skill is prepared")
    void preparedOnlyBows() {
        when(bows.isOnlyWhilePrepared(Role.ASSASSIN)).thenReturn(true);

        final EntityShootBowEvent unprepared = shot();
        listener.onAssassinShootBow(unprepared);
        when(bowSkill.isPrepared(assassin)).thenReturn(true);
        final EntityShootBowEvent prepared = shot();
        listener.onAssassinShootBow(prepared);

        verify(unprepared).setCancelled(true);
        verify(prepared, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("with prepared-only bows, a bow skill prepared on interactions lets the shot through")
    void preparedOnInteractions() {
        when(bows.isOnlyWhilePrepared(Role.ASSASSIN)).thenReturn(true);
        when(preparedArrows.isPrepared(assassin)).thenReturn(true);

        final EntityShootBowEvent prepared = shot();
        listener.onAssassinShootBow(prepared);

        verify(prepared, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("without prepared-only bows, an assassin shoots freely")
    void freeBows() {
        final EntityShootBowEvent shot = shot();
        listener.onAssassinShootBow(shot);

        verify(shot, never()).setCancelled(anyBoolean());
    }

    private EntityShootBowEvent shot() {
        final EntityShootBowEvent shot = mock(EntityShootBowEvent.class);
        when(shot.getEntity()).thenReturn(assassin);
        return shot;
    }

    private AssassinListener listener(ExtendedYamlConfiguration config) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig()).thenReturn(config);
        return new AssassinListener(champions, roles, effects, features, skills, bows, preparedArrows);
    }

    private static DamageEvent melee(PlayerMock damagee, PlayerMock damager) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee");
    }
}
