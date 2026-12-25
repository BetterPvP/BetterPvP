package me.mykindos.betterpvp.champions.champions.builds;

import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.Cooldown;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.statusbar.SkillSlot;
import me.mykindos.betterpvp.core.framework.statusbar.SkillSlots;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

import static me.mykindos.betterpvp.champions.champions.builds.BuildEditsTest.skill;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The slots beside the hotbar follow the class a player wears, its active build and the running cooldowns. */
@DisplayName("The skill slots beside the hotbar")
class BuildSkillSlotsTest {

    private static final Key ICON = Key.key("betterpvp", "menu/gui/classes/skills/riposte");

    private final RoleManager roles = mock(RoleManager.class);
    private final BuildManager builds = mock(BuildManager.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final SkillCharges charges = mock(SkillCharges.class);
    private final Player player = mock(Player.class);
    private final GamerBuilds own = new GamerBuilds(mock(Client.class));
    private final BuildSkillSlots slots = new BuildSkillSlots(roles, builds, cooldowns, charges);

    @BeforeEach
    void setUp() {
        final UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        when(builds.getObject(id.toString())).thenReturn(Optional.of(own));
    }

    @Test
    @DisplayName("are gone without a class")
    void noClassNoSlots() {
        when(roles.getRole(player)).thenReturn(Optional.empty());

        assertSame(SkillSlots.NONE, slots.apply(player));
    }

    @Test
    @DisplayName("show the build's skills with what is left of their cooldowns, and empty signs for the rest")
    void theBuildAndItsCooldowns() {
        wear(Role.KNIGHT);
        when(cooldowns.getAbilityRecharge(player, "Riposte"))
                .thenReturn(new Cooldown("Riposte", 1000, System.currentTimeMillis() - 250_000, true, false));

        final SkillSlots shown = slots.apply(player);

        assertEquals(2, shown.getLeft().size(), "a class without a bow has no bow slot");
        assertEquals(SkillSlot.of(SkillType.SWORD, ICON, 0).getIcon(), shown.getLeft().getFirst().getIcon());
        assertEquals(0.75, shown.getLeft().getFirst().getCooldown(), 0.01);
        assertEquals(SkillSlot.empty(SkillType.AXE), shown.getLeft().getLast());
        assertEquals(List.of(SkillSlot.empty(SkillType.PASSIVE_A), SkillSlot.empty(SkillType.PASSIVE_B),
                SkillSlot.empty(SkillType.GLOBAL)), shown.getRight());
    }

    @Test
    @DisplayName("put the bow on the outside for a class that uses one")
    void theBowIsOutside() {
        wear(Role.RANGER);

        final List<SkillSlot> left = slots.apply(player).getLeft();

        assertEquals(3, left.size());
        assertEquals(SkillSlot.empty(SkillType.BOW), left.getFirst());
        assertEquals(SkillSlot.of(SkillType.SWORD, ICON, 0), left.get(1), "a ready skill has no shade");
    }

    @Test
    @DisplayName("stay bright while a charge is left, although the next one is on its timer")
    void aChargeLeftIsReady() {
        final Skill riposte = wear(Role.KNIGHT);
        when(cooldowns.getAbilityRecharge(player, "Riposte"))
                .thenReturn(new Cooldown("Riposte", 1000, System.currentTimeMillis(), true, false));
        when(riposte.getChargeWait(player)).thenReturn(OptionalDouble.of(0));
        assertEquals(0, slots.apply(player).getLeft().getFirst().getCooldown());

        when(riposte.getChargeWait(player)).thenReturn(OptionalDouble.empty());
        when(charges.hasChargeLeft(player, riposte)).thenReturn(true);
        assertEquals(0, slots.apply(player).getLeft().getFirst().getCooldown());

        when(charges.hasChargeLeft(player, riposte)).thenReturn(false);
        assertEquals(1, slots.apply(player).getLeft().getFirst().getCooldown(), 0.01);
    }

    @Test
    @DisplayName("stay shaded without a charge, although no cooldown runs")
    void noChargeIsNotReady() {
        final Skill riposte = wear(Role.KNIGHT);
        when(riposte.getChargeWait(player)).thenReturn(OptionalDouble.of(1));

        assertEquals(1, slots.apply(player).getLeft().getFirst().getCooldown());
    }

    private Skill wear(Role role) {
        final Skill riposte = skill("Riposte", SkillType.SWORD, 5);
        when(riposte.getIcon()).thenReturn(ICON);
        when(riposte.getChargeWait(player)).thenReturn(OptionalDouble.empty());
        final RoleBuild build = new RoleBuild(1, UUID.randomUUID(), role, 1);
        build.setSkill(SkillType.SWORD, riposte, 1);
        own.getBuilds().add(build);
        when(roles.getRole(player)).thenReturn(Optional.of(role));
        return riposte;
    }
}
