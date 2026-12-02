package me.mykindos.betterpvp.core.framework.statusbar;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.GameMode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The combat HUD: a vulnerable player in combat sees their health and energy as numbers over the bars, with any bonus
 * shown after them, and the health colours follow the most urgent tinting effect. Anyone else sees only what the
 * action bar had queued.
 */
class StatusBarTest {

    private final EntityHealthService health = mock(EntityHealthService.class);
    private final EnergyService energy = mock(EnergyService.class);
    private final CombatFeaturesService combat = mock(CombatFeaturesService.class);
    private final EffectManager effects = mock(EffectManager.class);
    private PlayerMock player;
    private Gamer gamer;
    private StatusBarController controller;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        gamer = new Gamer(1, player.getUniqueId().toString());
        when(combat.isActive(player)).thenReturn(true);
        when(health.getHealth(player)).thenReturn(23.5);
        when(health.getMaxHealth(player)).thenReturn(20.0);
        when(health.getBonusHealth(player)).thenReturn(3.5);
        when(energy.getMaxEnergy()).thenReturn(150.0);
        when(energy.getEnergy(player.getUniqueId())).thenReturn(80.2);
        when(energy.getMax(player.getUniqueId())).thenReturn(175.0);
        controller = new StatusBarController(health, energy, combat, effects);
        final Client client = mock(Client.class);
        when(client.getGamer()).thenReturn(gamer);
        new StatusBarListener(controller).onJoin(new ClientJoinEvent(client, player));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void joiningGivesThePlayerTheStatusBar() {
        assertInstanceOf(StatusBar.class, gamer.getActionBar());
    }

    @Test
    void theHudShowsHealthAndEnergyWithTheirBonuses() {
        gamer.getActionBar().show(gamer);

        final List<TextComponent> texts = texts(player.nextActionBar());
        assertTrue(has(texts, "24/20"), "health is rounded up");
        assertTrue(has(texts, "+4"), "the bonus follows it");
        assertTrue(has(texts, "81/150"));
        assertTrue(has(texts, "+25"), "the energy boost follows it");
    }

    @Test
    void theHealthColoursFollowTheMostUrgentTint() {
        gamer.getActionBar().show(gamer);
        final TextColor plain = colourOf(texts(player.nextActionBar()), "24/20");

        when(effects.hasEffect(eq(player), same(EffectTypes.POISON))).thenReturn(true);
        gamer.getActionBar().show(gamer);
        assertEquals(EffectTypes.POISON.healthBarTint().getBase(), colourOf(texts(player.nextActionBar()), "24/20"));

        when(effects.hasEffect(eq(player), same(EffectTypes.VULNERABILITY))).thenReturn(true);
        gamer.getActionBar().show(gamer);
        assertEquals(((HealthBarTint) EffectTypes.VULNERABILITY).healthBarTint().getBase(),
                colourOf(texts(player.nextActionBar()), "24/20"), "vulnerability outranks poison");
        assertNotEquals(plain, EffectTypes.POISON.healthBarTint().getBase());
    }

    @Test
    void outsideCombatOnlyTheQueuedMessageShows() {
        when(combat.isActive(player)).thenReturn(false);
        gamer.getActionBar().add(1, new DisplayObject<>(g -> Component.text("Leap ready")));

        gamer.getActionBar().show(gamer);

        final List<TextComponent> texts = texts(player.nextActionBar());
        assertTrue(has(texts, "Leap ready"));
        assertTrue(texts.stream().noneMatch(text -> text.content().contains("/20")));
    }

    @Test
    void aQueuedMessageRidesAboveTheHud() {
        gamer.getActionBar().add(1, new DisplayObject<>(g -> Component.text("Leap ready")));

        gamer.getActionBar().show(gamer);

        final List<TextComponent> texts = texts(player.nextActionBar());
        assertTrue(has(texts, "Leap ready"));
        assertTrue(has(texts, "24/20"));
    }

    @Test
    void creativePlayersGetNoHud() {
        player.setGameMode(GameMode.CREATIVE);

        gamer.getActionBar().show(gamer);

        final Component shown = player.nextActionBar();
        assertNotNull(shown);
        assertTrue(texts(shown).stream().noneMatch(text -> text.content().contains("/20")));
    }

    private static boolean has(List<TextComponent> texts, String content) {
        return texts.stream().anyMatch(text -> text.content().equals(content));
    }

    private static TextColor colourOf(List<TextComponent> texts, String content) {
        final Optional<TextComponent> found = texts.stream().filter(text -> text.content().equals(content)).findFirst();
        return found.orElseThrow().color();
    }

    private static List<TextComponent> texts(Component root) {
        final List<TextComponent> found = new ArrayList<>();
        collect(root, found);
        return found;
    }

    private static void collect(Component component, List<TextComponent> found) {
        if (component instanceof TextComponent text) {
            found.add(text);
        }
        component.children().forEach(child -> collect(child, found));
    }
}
