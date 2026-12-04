package me.mykindos.betterpvp.champions.champions.skills.listeners;

import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillEquipEvent;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionUseEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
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
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins when a skill may be used and what using, equipping and unequipping one does: the gates, and the costs and start
 * that a skill's interaction runs from inside the use event. The slowness, levitation, silence and stun gates are left out: their potion and effect types need a
 * running Paper server and Core plugin to load, which a plugin's unit tests do not have.
 */
@DisplayName("Using a skill")
class SkillListenerTest {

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
        listener = new SkillListener(new SkillUseGates(new InLiquidOnly()));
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
    @DisplayName("a skill on interactions pays its costs where the listener did, and refused costs cancel the use")
    void costs() {
        final IChampionsSkill skill = skill(IChampionsSkill.class);
        final boolean[] paid = {false};

        PlayerUseSkillEvent event = use(skill, () -> false, () -> true);
        listener.onUseSkill(event);
        assertTrue(event.isCancelled(), "refused");

        event = use(skill, () -> paid[0] = true, () -> true);
        listener.onUseSkill(event);
        assertTrue(paid[0], "paid");
        assertFalse(event.isCancelled(), "paid");
    }

    @Test
    @DisplayName("finishing a use starts the skill, and a refused start cancels the use")
    void finish() {
        final IChampionsSkill skill = skill(IChampionsSkill.class);
        when(skill.displayWhenUsed()).thenReturn(false);
        final boolean[] started = {false};

        PlayerUseSkillEvent event = use(skill, () -> true, () -> started[0] = true);
        listener.onFinishUseSkill(event);
        assertTrue(started[0], "started");
        assertFalse(event.isCancelled(), "started");

        event = use(skill, () -> true, () -> false);
        listener.onFinishUseSkill(event);
        assertTrue(event.isCancelled(), "refused");
    }

    @Test
    @DisplayName("a use event that no interaction fired runs nothing")
    void plainUseEvent() {
        final IChampionsSkill skill = skill(IChampionsSkill.class);
        final PlayerUseSkillEvent event = use(skill);

        listener.onUseSkill(event);
        listener.onFinishUseSkill(event);

        assertFalse(event.isCancelled());
        verify(skill, never()).displayWhenUsed();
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

    /** A use fired by a skill's interaction, which pays and starts as given. */
    private PlayerUseSkillEvent use(IChampionsSkill skill, BooleanSupplier payCosts, BooleanSupplier activate) {
        return new SkillInteractionUseEvent(player, skill, 1, new SkillInteractionUseEvent.Use() {
            @Override
            public boolean payCosts() {
                return payCosts.getAsBoolean();
            }

            @Override
            public boolean activate() {
                return activate.getAsBoolean();
            }
        });
    }

    /** A usable, enabled skill of {@code type} named Test, allowing none of the conditions that refuse a skill. */
    private <T extends IChampionsSkill> T skill(Class<T> type) {
        final T skill = mock(type);
        when(skill.getName()).thenReturn("Test");
        when(skill.getClassType()).thenReturn(Role.KNIGHT);
        when(skill.getDisplayName()).thenReturn(Component.text("Test"));
        when(skill.isEnabled()).thenReturn(true);
        when(skill.canUseWhileSlowed()).thenReturn(false);
        when(skill.canUseWhileLevitating()).thenReturn(false);
        when(skill.canUseInLiquid()).thenReturn(false);
        when(skill.canUseWhileSilenced()).thenReturn(false);
        when(skill.canUseWhileStunned()).thenReturn(false);
        when(skill.ignoreNegativeEffects()).thenReturn(false);
        return skill;
    }
}
