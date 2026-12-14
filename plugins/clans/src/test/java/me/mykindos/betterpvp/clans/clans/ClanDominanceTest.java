package me.mykindos.betterpvp.clans.clans;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What a kill between enemy clans does to their dominance, and the short dominance tag shown next to an enemy's name.
 */
class ClanDominanceTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanManager manager;
    private ClanDominance dominance;
    private long nextId = 1;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        manager = harness.getComponent().clanManager();
        dominance = harness.getComponent().clanDominance();
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aKillOnAnEnemyWithNoDominanceGivesTheKillerTheKillsWorth() {
        final Clan wolves = clan("Wolves");
        final Clan bears = clan("Bears");
        final ClanEnemy wolvesOnBears = enemies(wolves, bears);
        final ClanEnemy bearsOnWolves = bears.getEnemy(wolves).orElseThrow();

        assertEquals(5.0, dominance.applyDominance(bears, wolves));

        assertEquals(5.0, wolvesOnBears.getDominance(), "The killers gain");
        assertEquals(0.0, bearsOnWolves.getDominance(), "Nothing to take from the killed");
    }

    @Test
    void aKillOnAnEnemyAheadWinsBackTheirDominanceInstead() {
        final Clan wolves = clan("Wolves");
        final Clan bears = clan("Bears");
        final ClanEnemy wolvesOnBears = enemies(wolves, bears);
        final ClanEnemy bearsOnWolves = bears.getEnemy(wolves).orElseThrow();
        bearsOnWolves.setDominance(20);

        assertEquals(5.0, dominance.applyDominance(bears, wolves));

        assertEquals(15.0, bearsOnWolves.getDominance(), "The killed lose what they had");
        assertEquals(0.0, wolvesOnBears.getDominance(), "The killers gain nothing until the killed are back to none");
    }

    @Test
    void withPillagingOffAKillThatWouldPillageChangesNothing() {
        setRule("clans.pillage.enabled", false);
        final Clan wolves = clan("Wolves");
        final Clan bears = clan("Bears");
        final ClanEnemy wolvesOnBears = enemies(wolves, bears);
        wolvesOnBears.setDominance(97);

        assertEquals(5.0, dominance.applyDominance(bears, wolves), "The kill is still worth its dominance");
        assertEquals(97.0, wolvesOnBears.getDominance(), "But none of it is applied");
    }

    @Test
    void theShortTagShowsTheClansStandingWithTheSameSignAsTheFullOne() {
        final Clan wolves = clan("Wolves");
        final Clan bears = clan("Bears");
        final ClanEnemy wolvesOnBears = enemies(wolves, bears);
        final ClanEnemy bearsOnWolves = bears.getEnemy(wolves).orElseThrow();

        assertEquals(Component.text(" 0", NamedTextColor.WHITE), dominance.getSimpleDominanceString(wolves, bears));

        wolvesOnBears.setDominance(40);
        assertEquals(Component.text(" +40.0%", NamedTextColor.GREEN),
                dominance.getSimpleDominanceString(wolves, bears), "Wolves are ahead");
        assertEquals("<gray> (<green>+40.0%<gray>)", dominance.getDominanceString(wolves, bears), "The full tag agrees");
        assertEquals(Component.text(" -40.0%", NamedTextColor.RED),
                dominance.getSimpleDominanceString(bears, wolves), "Bears are behind");
        assertEquals("<gray> (<red>-40.0%<gray>)", dominance.getDominanceString(bears, wolves), "The full tag agrees");

        wolvesOnBears.setDominance(96);
        assertEquals(Component.text(" +96.0%", NamedTextColor.LIGHT_PURPLE),
                dominance.getSimpleDominanceString(wolves, bears), "The wolves' next kill pillages");
        assertEquals(Component.text(" -96.0%", NamedTextColor.LIGHT_PURPLE),
                dominance.getSimpleDominanceString(bears, wolves), "The bears are one death from a pillage");

        wolvesOnBears.setDominance(0);
        bearsOnWolves.setDominance(40);
        assertEquals(Component.text(" -40.0%", NamedTextColor.RED),
                dominance.getSimpleDominanceString(wolves, bears), "Bears are ahead");
        assertEquals(Component.empty(), dominance.getSimpleDominanceString(wolves, clan("Foxes")), "Not enemies");
    }

    /** Makes the two clans enemies of each other at no dominance, returning the first's entry on the second. */
    private static ClanEnemy enemies(Clan clan, Clan other) {
        final ClanEnemy entry = new ClanEnemy(other, 0);
        clan.getEnemies().add(entry);
        other.getEnemies().add(new ClanEnemy(clan, 0));
        return entry;
    }

    private Clan clan(String name) {
        final Clan clan = new Clan(nextId++);
        clan.setName(name);
        manager.addObject(clan.getId(), clan);
        return clan;
    }

    private void setRule(String path, Object value) {
        harness.getPlugin().getConfig("config").set(path, value);
        harness.getPlugin().getReloadables().forEach(Reloadable::reload);
    }
}
