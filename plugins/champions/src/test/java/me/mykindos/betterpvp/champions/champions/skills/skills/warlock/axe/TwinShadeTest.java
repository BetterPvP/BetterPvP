package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.utilities.MobPathfinder;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.utilities.model.data.CustomDataType;
import org.bukkit.entity.Vindicator;
import org.bukkit.event.entity.EntityDeathEvent;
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

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Twin Shade (CLANS-304): Clone's uses are paid with charges, and two of the warlock's clones can be out at once,
 * each going when its own lifetime is up. Clone itself still allows one.
 */
@DisplayName("Twin Shade")
class TwinShadeTest {

    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private final SkillCharges charges = mock(SkillCharges.class);
    private MockedStatic<JavaPlugin> plugin;
    /** The clones taken out of the world: removing one for real needs LibsDisguises, which tests don't have. */
    private final List<Vindicator> removed = new ArrayList<>();
    private PlayerMock warlock;
    private CloneInteraction clone;

    @BeforeEach
    void setUp() {
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        final ServerMock server = MockBukkit.mock();
        // The protection effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        warlock = server.addPlayer("Warlock");

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Clone skill = new Clone(champions, manager);
        skill.loadConfig();
        clone = new CloneInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class), champions, manager) {
            @Override
            void removeClone(Vindicator mob) {
                removed.add(mob);
            }
        };
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("with one clone out, Clone refuses another and Twin Shade doesn't stop at one")
    void oneOut() {
        clone.track(warlock, mob(), mock(MobPathfinder.class), later());

        assertFalse(clone.spawn(warlock, 1, 1).isSuccess(), "Clone allows one");
        assertEquals(1, clone.cloneCount(warlock));
    }

    @Test
    @DisplayName("with two clones out, Twin Shade refuses a third")
    void twoOut() {
        clone.track(warlock, mob(), mock(MobPathfinder.class), later());
        clone.track(warlock, mob(), mock(MobPathfinder.class), later());

        final TwinShadeInteraction twin = new TwinShadeInteraction(clone, charges, 2);
        final InteractionResult third = twin.start(warlock, 1, new InteractionContext());
        assertFalse(third.isSuccess());
        assertEquals(2, clone.cloneCount(warlock));
    }

    @Test
    @DisplayName("each clone goes when its own lifetime is up")
    void ownLifetimes() {
        final Vindicator first = mob();
        final Vindicator second = mob();
        clone.track(warlock, first, mock(MobPathfinder.class), System.currentTimeMillis() - 1);
        clone.track(warlock, second, mock(MobPathfinder.class), later());

        clone.onUpdate();
        assertEquals(1, clone.cloneCount(warlock));
        assertSame(second, clone.cloneOf(warlock));
        assertEquals(List.of(first), removed);
    }

    @Test
    @DisplayName("one clone dying leaves the other out")
    void oneDies() {
        final Vindicator first = mob();
        final Vindicator second = mob();
        clone.track(warlock, first, mock(MobPathfinder.class), later());
        clone.track(warlock, second, mock(MobPathfinder.class), later());

        clone.onDeathEvent(new EntityDeathEvent(first, mock(org.bukkit.damage.DamageSource.class), new ArrayList<>()));
        assertEquals(1, clone.cloneCount(warlock));
        assertSame(second, clone.cloneOf(warlock));
        assertEquals(List.of(first), removed);
    }

    @Test
    @DisplayName("the warlock dying takes both clones")
    void ownerDies() {
        final Vindicator first = mob();
        final Vindicator second = mob();
        clone.track(warlock, first, mock(MobPathfinder.class), later());
        clone.track(warlock, second, mock(MobPathfinder.class), later());

        clone.onDeathEvent(new EntityDeathEvent(warlock, mock(org.bukkit.damage.DamageSource.class), new ArrayList<>()));
        assertEquals(0, clone.cloneCount(warlock));
        assertEquals(List.of(first, second), removed);
    }

    private Vindicator mob() {
        final Vindicator mob = mock(Vindicator.class, RETURNS_DEEP_STUBS);
        when(mob.getPersistentDataContainer().has(CoreNamespaceKeys.OWNER, CustomDataType.UUID)).thenReturn(true);
        when(mob.getPersistentDataContainer().get(CoreNamespaceKeys.OWNER, CustomDataType.UUID))
                .thenReturn(warlock.getUniqueId());
        return mob;
    }

    private static long later() {
        return System.currentTimeMillis() + 60_000;
    }
}
