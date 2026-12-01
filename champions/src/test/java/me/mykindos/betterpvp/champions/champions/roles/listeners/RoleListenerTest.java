package me.mykindos.betterpvp.champions.champions.roles.listeners;

import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.DeleteBuildEvent;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.roles.RoleSoundProvider;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeCause;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeEvent;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.death.events.CustomDeathMessageEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What a player is shown when their build changes, and how roles mark names in death messages. The role-change messages
 * play a sound, which needs a running server, so they are left to tests on the plugin harness.
 */
@DisplayName("Role changes as players see them")
class RoleListenerTest {

    private final RoleManager roles = mock(RoleManager.class);
    private final BuildManager builds = mock(BuildManager.class);
    private final CombatFeaturesService combat = mock(CombatFeaturesService.class);
    private final RoleSoundProvider sounds = mock(RoleSoundProvider.class);
    private final RoleListener listener = new RoleListener(roles, mock(ClientManager.class, RETURNS_DEEP_STUBS), builds,
            sounds, combat);
    private final Player player = mock(Player.class);
    private final RoleBuild knightBuild = new RoleBuild(1, UUID.randomUUID(), Role.KNIGHT, 1);

    @BeforeEach
    void setUp() {
        final UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        final GamerBuilds gamerBuilds = new GamerBuilds(mock(Client.class));
        gamerBuilds.getBuilds().add(knightBuild);
        when(builds.getObject(id.toString())).thenReturn(Optional.of(gamerBuilds));
    }

    @Test
    @DisplayName("joining re-reads the player's armor, and leaving or being removed forgets the role")
    void joinAndLeaveKeepTheStoreInStep() {
        final Zombie zombie = mock(Zombie.class);

        listener.onJoin(new PlayerJoinEvent(player, Component.empty()));
        listener.onLeave(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        final EntityRemoveEvent removed = mock(EntityRemoveEvent.class);
        when(removed.getEntity()).thenReturn(zombie);
        listener.onRemove(removed);

        verify(roles).refreshRole(player, RoleChangeCause.JOIN_BOOTSTRAP);
        verify(roles).cleanUp(player);
        verify(roles).cleanUp(zombie);
    }

    @Test
    @DisplayName("a mob changing role makes no sound")
    void mobsAreSilent() {
        final LivingEntity zombie = mock(Zombie.class);

        listener.onRoleChange(new RoleChangeEvent(zombie, Role.BRUTE, null, RoleChangeCause.EXTERNAL));

        verify(zombie, never()).getWorld();
    }

    @Test
    @DisplayName("applying or deleting a build of the role the player wears shows the build, in combat only")
    void buildChangesForTheWornRoleShowTheBuild() {
        when(roles.getRole(player)).thenReturn(Optional.of(Role.KNIGHT));
        final RoleBuild bruteBuild = new RoleBuild(1, UUID.randomUUID(), Role.BRUTE, 1);

        when(combat.isActive(player)).thenReturn(false);
        listener.onApplyBuild(new ApplyBuildEvent(player, null, knightBuild, knightBuild));
        verify(player, never()).sendMessage(any(Component.class));

        when(combat.isActive(player)).thenReturn(true);
        listener.onApplyBuild(new ApplyBuildEvent(player, null, knightBuild, bruteBuild));
        verify(player, never()).sendMessage(any(Component.class));
        listener.onApplyBuild(new ApplyBuildEvent(player, null, knightBuild, knightBuild));
        listener.onDeleteBuild(new DeleteBuildEvent(player, null, knightBuild));
        verify(player, times(2)).sendMessage(any(Component.class));
    }

    @Test
    @DisplayName("a player with no builds is shown nothing for their role")
    void noBuildsNothingToShow() {
        final Player stranger = mock(Player.class);
        when(stranger.getUniqueId()).thenReturn(UUID.randomUUID());
        when(builds.getObject(any(String.class))).thenReturn(Optional.empty());

        assertEquals(Component.empty(), listener.equipMessage(stranger, Role.KNIGHT));
    }

    @Test
    @DisplayName("damage uses the role sounds")
    void damageUsesRoleSounds() {
        final DamageEvent damage = mock(DamageEvent.class);

        listener.damageSound(damage);

        verify(damage).setSoundProvider(sounds);
    }

    @Test
    @DisplayName("a death message puts the role's icon before the name of an entity that has one")
    void deathMessagesMarkTheRole() {
        final CustomDeathMessageEvent death = mock(CustomDeathMessageEvent.class);
        final Function<LivingEntity, Component> plain = entity -> Component.text("Steve");
        when(death.getNameFormat()).thenReturn(plain);
        final LivingEntity assassin = mock(LivingEntity.class);
        final LivingEntity nobody = mock(LivingEntity.class);
        when(roles.getRole(assassin)).thenReturn(Optional.of(Role.ASSASSIN));
        when(roles.getRole(nobody)).thenReturn(Optional.empty());

        listener.onDeath(death);

        @SuppressWarnings("unchecked") final ArgumentCaptor<Function<LivingEntity, Component>> format =
                ArgumentCaptor.forClass(Function.class);
        verify(death).setNameFormat(format.capture());
        assertEquals(Component.text("Steve"), format.getValue().apply(nobody));
        final Component marked = format.getValue().apply(assassin);
        assertNotEquals(Component.text("Steve"), marked);
        assertEquals(List.of(Component.text("Steve")), marked.children().stream()
                .filter(child -> child.equals(Component.text("Steve"))).toList());
    }
}
