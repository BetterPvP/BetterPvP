package me.mykindos.betterpvp.champions.champions.skills.listeners;

import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillEquipEvent;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * Pins when a skill may be used and what using, equipping and unequipping one does, before SkillListener is split
 * (CLANS-121). The slowness, levitation, silence and stun gates are left out: their potion and effect types need a
 * running Paper server and Core plugin to load, which a plugin's unit tests do not have.
 */
@DisplayName("Using a skill")
class SkillListenerTest {

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final CombatFeaturesService combat = mock(CombatFeaturesService.class);
    private final Player player = mock(Player.class);
    private SkillListener listener;
    private SkillLoadoutListener loadout;
    private static boolean serverSet;

    @BeforeAll
    static void server() throws ReflectiveOperationException {
        if (Bukkit.getServer() == null) {
            // setServer would boot Paper's build info, which a plugin's test classpath can't
            serverField().set(null, mock(Server.class, RETURNS_DEEP_STUBS));
            serverSet = true;
        }
    }

    // A server left in place stops later test classes from starting MockBukkit
    @AfterAll
    static void clearServer() throws ReflectiveOperationException {
        if (serverSet) {
            serverField().set(null, null);
            serverSet = false;
        }
    }

    private static Field serverField() throws NoSuchFieldException {
        final Field field = Bukkit.class.getDeclaredField("server");
        field.setAccessible(true);
        return field;
    }

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        final Block ground = mock(Block.class);
        when(ground.getType()).thenReturn(Material.AIR);
        final Location standing = mock(Location.class);
        when(standing.getBlock()).thenReturn(ground);
        when(player.getLocation()).thenReturn(standing);
        when(player.isSwimming()).thenReturn(false);
        when(player.isInBubbleColumn()).thenReturn(false);
        listener = new SkillListener(mock(ChampionsSkillManager.class), new SkillUseGates(new InLiquidOnly()),
                new SkillCosts(cooldowns, mock(EnergyService.class), SkillStatService.unmodified()));
        loadout = new SkillLoadoutListener(mock(BuildManager.class), mock(RoleManager.class), clients, combat);
    }

    @Test
    @DisplayName("a disabled skill is refused")
    void disabled() {
        final IChampionsSkill skill = skill(IChampionsSkill.class);
        when(skill.isEnabled()).thenReturn(false);
        final PlayerUseSkillEvent event = use(skill);

        listener.onUseSkillDisabled(event);

        assertTrue(event.isCancelled());
    }

    @Test
    @DisplayName("being in liquid refuses a skill that does not allow it, and not one that does")
    void inLiquid() {
        final IChampionsSkill skill = skill(IChampionsSkill.class);
        when(player.isSwimming()).thenReturn(true);

        PlayerUseSkillEvent event = use(skill);
        listener.onUseSkillWhileImpaired(event);
        assertTrue(event.isCancelled(), "in liquid");

        when(skill.canUseInLiquid()).thenReturn(true);
        event = use(skill);
        listener.onUseSkillWhileImpaired(event);
        assertFalse(event.isCancelled(), "allowed in liquid");
    }

    @Test
    @DisplayName("a skill still cooling down is refused, and one that is ready starts its cooldown")
    void cooldown() {
        final CooldownSkill skill = skill(CooldownSkill.class);
        when(skill.getCooldown(anyInt())).thenReturn(5.0);

        when(cooldowns.use(eq(player), eq("Test"), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(),
                anyInt())).thenReturn(false);
        PlayerUseSkillEvent event = use(skill);
        listener.onUseSkill(event);
        assertTrue(event.isCancelled(), "still cooling down");

        when(cooldowns.use(eq(player), eq("Test"), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(), any(),
                anyInt())).thenReturn(true);
        event = use(skill);
        listener.onUseSkill(event);
        assertFalse(event.isCancelled(), "ready");
    }

    @Test
    @DisplayName("a delayed skill starts its cooldown only once the player stops using it, and cannot be used twice meanwhile")
    void delayedCooldown() {
        final CooldownSkill skill = skill(CooldownSkill.class);
        when(skill.isDelayedSkill()).thenReturn(true);
        when(skill.getCooldown(anyInt())).thenReturn(5.0);
        when(skill.canUse(player)).thenReturn(true);
        final PlayerUseSkillEvent first = use(skill);

        listener.onUseSkill(first);
        assertFalse(first.isCancelled());
        final PlayerUseSkillEvent second = use(skill);
        listener.onUseSkill(second);
        assertTrue(second.isCancelled(), "already in use");

        when(skill.isUsingSkill(player)).thenReturn(true);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenReturn(player);
            when(player.isOnline()).thenReturn(true);
            listener.processDelayedCooldowns();
            verify(cooldowns, never()).use(eq(player), eq("Test"), anyDouble(), anyBoolean(), anyBoolean(),
                    anyBoolean(), any(), anyInt());

            when(skill.isUsingSkill(player)).thenReturn(false);
            listener.processDelayedCooldowns();
            verify(cooldowns).use(eq(player), eq("Test"), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(),
                    any(), anyInt());
        }
    }

    @Test
    @DisplayName("finishing a use activates an interact skill, and a refused activation cancels the use")
    void finishInteract() {
        final InteractSkill skill = mock(InteractSkill.class,
                withSettings().extraInterfaces(IChampionsSkill.class));
        final IChampionsSkill asSkill = (IChampionsSkill) skill;
        when(asSkill.getClassType()).thenReturn(Role.KNIGHT);
        when(asSkill.getDisplayName()).thenReturn(Component.text("Test"));
        when(asSkill.displayWhenUsed()).thenReturn(false);
        when(skill.activate(player, 1)).thenReturn(false);
        final PlayerUseSkillEvent event = new PlayerUseSkillEvent(player, asSkill, 1);

        listener.onFinishUseSkill(event);

        verify(skill).activate(player, 1);
        assertTrue(event.isCancelled());
    }

    @Test
    @DisplayName("finishing a use toggles a toggle skill")
    void finishToggle() {
        final ToggleSkill skill = mock(ToggleSkill.class,
                withSettings().extraInterfaces(IChampionsSkill.class));
        final IChampionsSkill asSkill = (IChampionsSkill) skill;
        when(asSkill.displayWhenUsed()).thenReturn(false);

        listener.onFinishUseSkill(new PlayerUseSkillEvent(player, asSkill, 2));

        verify(skill).toggle(player, 2);
    }

    @Test
    @DisplayName("equipping a skill tracks the player only while combat features are on, and unequipping lets go")
    void equipAndDequip() {
        final Skill skill = mock(Skill.class);
        final BuildSkill buildSkill = mock(BuildSkill.class);
        when(buildSkill.getSkill()).thenReturn(skill);
        final Gamer gamer = clients.search().online(player).getGamer();

        when(combat.isActive(player)).thenReturn(false);
        loadout.onSkillEquip(new SkillEquipEvent(player, buildSkill, null, null));
        verify(skill, never()).trackPlayer(any(), any());

        when(combat.isActive(player)).thenReturn(true);
        loadout.onSkillEquip(new SkillEquipEvent(player, buildSkill, null, null));
        verify(skill).trackPlayer(player, gamer);

        loadout.onSkillDequip(new SkillDequipEvent(player, buildSkill, null, null));
        verify(skill).invalidatePlayer(player, gamer);
    }

    /** Answers the gates as if only swimming impairs a player. */
    private static final class InLiquidOnly implements SkillUseGates.Conditions {

        @Override
        public boolean slowed(Player player) {
            return false;
        }

        @Override
        public boolean levitating(Player player) {
            return false;
        }

        @Override
        public boolean inLiquid(Player player) {
            return player.isSwimming();
        }

        @Override
        public boolean silenced(Player player) {
            return false;
        }

        @Override
        public boolean stunned(Player player) {
            return false;
        }
    }

    private PlayerUseSkillEvent use(IChampionsSkill skill) {
        return new PlayerUseSkillEvent(player, skill, 1);
    }

    /** A usable, enabled skill of {@code type} named Test, allowing none of the conditions that refuse a skill. */
    private <T extends IChampionsSkill> T skill(Class<T> type) {
        final T skill = mock(type);
        when(skill.getName()).thenReturn("Test");
        when(skill.getClassType()).thenReturn(Role.KNIGHT);
        when(skill.getDisplayName()).thenReturn(Component.text("Test"));
        when(skill.isEnabled()).thenReturn(true);
        when(skill.canUse(any())).thenReturn(true);
        when(skill.canUseWhileSlowed()).thenReturn(false);
        when(skill.canUseWhileLevitating()).thenReturn(false);
        when(skill.canUseInLiquid()).thenReturn(false);
        when(skill.canUseWhileSilenced()).thenReturn(false);
        when(skill.canUseWhileStunned()).thenReturn(false);
        when(skill.ignoreNegativeEffects()).thenReturn(false);
        when(cooldowns.hasCooldown(any(), anyString())).thenReturn(false);
        return skill;
    }
}
