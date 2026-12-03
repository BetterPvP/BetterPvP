package me.mykindos.betterpvp.core.cutscene.hud;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cutscene.Cutscene;
import me.mykindos.betterpvp.core.cutscene.CutsceneConfig;
import me.mykindos.betterpvp.core.cutscene.CutsceneSession;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import me.mykindos.betterpvp.core.utilities.model.display.actionbar.ActionBarOverrides;
import me.mykindos.betterpvp.core.utilities.model.display.bossbar.BossBarOverlay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.title.Title;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The letterbox bars a viewer watches through, and how they are put on and taken off the player's HUD. */
class CutsceneHudTest {

    private static final char TOP = '';
    private static final char BOTTOM = '';

    @SuppressWarnings("unchecked")
    private final TypedConfig<CutsceneConfig> config = mock(TypedConfig.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final ConversationManager conversations = mock(ConversationManager.class);
    private final Gamer gamer = mock(Gamer.class);
    private final ActionBarOverrides actionBars = mock(ActionBarOverrides.class);
    private final BossBarOverlay bossBar = mock(BossBarOverlay.class);
    private final Letterbox letterbox = new Letterbox(config);
    private final CutsceneHud hud = new CutsceneHud(letterbox, clients, conversations);
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        when(clients.search().online(player).getGamer()).thenReturn(gamer);
        when(gamer.getActionBarOverrides()).thenReturn(actionBars);
        when(gamer.getBossBarOverlay()).thenReturn(bossBar);
        when(gamer.getPlayer()).thenReturn(player);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theBarsSlideInOverTheirTicksAndThenHoldAtTheirHeight() {
        bars(65, 56, 6);

        assertEquals(Component.empty(), letterbox.top(0));
        assertEquals(String.valueOf((char) (BOTTOM + 14)), glyph(letterbox.bottom(3)), "half way in, half the height");
        assertEquals(String.valueOf((char) (TOP + 32)), glyph(letterbox.top(6)));
        assertEquals(String.valueOf((char) (TOP + 32)), glyph(letterbox.top(600)));
        assertTrue(letterbox.hasBars());
    }

    @Test
    void withNoSlideTheBarsAreThereAtOnceAndTooTallBarsAreCapped() {
        bars(500, 0, 0);

        assertEquals(String.valueOf((char) (TOP + 48)), glyph(letterbox.top(0)));
        assertEquals(Component.empty(), letterbox.bottom(0));
        assertTrue(letterbox.hasBars(), "one bar is enough");
    }

    @Test
    void withoutBarsTheHudIsLeftAlone() {
        bars(0, 0, 0);
        final CutsceneSession session = session();

        hud.attach(player, session);

        assertFalse(letterbox.hasBars());
        assertNull(session.getActionBar());
        verifyNoInteractions(actionBars, bossBar);
    }

    @Test
    void attachingTakesOverTheActionBarAndTheBossBarSlot() {
        bars(64, 56, 0);
        final CutsceneSession session = session();

        hud.attach(player, session);

        verify(actionBars).push(200, session.getActionBar());
        verify(bossBar).add(session.getOverlay());
        verify(bossBar).setExclusive(session.getOverlay());
        assertEquals(String.valueOf((char) (TOP + 32)), glyph(session.getOverlay().getProvider().apply(gamer)));

        session.getActionBar().show(gamer);
        assertEquals(String.valueOf((char) (BOTTOM + 28)), glyph(player.nextActionBar()));
    }

    @Test
    void dialogueIsShownUnderTheBottomBar() {
        bars(64, 56, 0);
        when(conversations.renderFor(player)).thenReturn(Component.text("Captain: Hold fast!"));
        final CutsceneSession session = session();
        hud.attach(player, session);

        session.getActionBar().show(gamer);

        final List<String> texts = texts(player.nextActionBar());
        assertEquals("Captain: Hold fast!", texts.getLast());
        assertTrue(texts.contains(String.valueOf((char) (BOTTOM + 28))));
    }

    @Test
    void detachingGivesTheHudBack() {
        bars(64, 56, 0);
        final CutsceneSession session = session();
        hud.attach(player, session);
        final CutsceneActionBar bar = session.getActionBar();
        final DisplayObject<Component> overlay = session.getOverlay();
        player.showTitle(Title.title(Component.text("a"), Component.text("b")));

        hud.detach(player, session);

        verify(actionBars).remove(bar);
        verify(bossBar).setExclusive(null);
        verify(bossBar).remove(overlay);
        assertNull(session.getActionBar());
        assertNull(session.getOverlay());
    }

    @Test
    void detachingASessionThatNeverAttachedOnlyClearsTheTitle() {
        hud.detach(player, session());

        verify(actionBars, never()).remove(any());
        verify(bossBar, never()).setExclusive(null);
    }

    @Test
    void aBarForAPlayerWhoLeftShowsNothingAndAnEmptyRenderClearsTheBar() {
        final Gamer gone = mock(Gamer.class);
        final CutsceneActionBar bar = new CutsceneActionBar(ignored -> {
            throw new AssertionError("nobody to render for");
        });

        bar.show(gone);
        new CutsceneActionBar(ignored -> null).show(gamer);

        assertEquals(Component.empty(), player.nextActionBar());
    }

    private void bars(int top, int bottom, int slide) {
        when(config.get()).thenReturn(new CutsceneConfig(top, bottom, slide));
    }

    private CutsceneSession session() {
        return new CutsceneSession(player.getUniqueId(), Cutscene.builder("tour").build(), false);
    }

    /** The one glyph a bar is tiled from. */
    private static String glyph(Component bar) {
        return texts(bar).stream().filter(text -> !text.isEmpty()).findFirst().orElseThrow();
    }

    private static List<String> texts(Component component) {
        final List<String> texts = new ArrayList<>();
        collect(component, texts);
        return texts;
    }

    private static void collect(Component component, List<String> texts) {
        if (component instanceof TextComponent text) {
            texts.add(text.content());
        }
        if (component instanceof TranslatableComponent translatable) {
            translatable.arguments().forEach(argument -> collect(argument.asComponent(), texts));
        }
        component.children().forEach(child -> collect(child, texts));
    }
}
