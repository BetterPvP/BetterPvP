package me.mykindos.betterpvp.core.framework.sidebar;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.translation.GlobalTranslator;
import net.kyori.adventure.translation.TranslationStore;
import net.megavex.scoreboardlibrary.api.ScoreboardLibrary;
import net.megavex.scoreboardlibrary.api.sidebar.component.SidebarComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Answers;
import org.mockito.MockedStatic;

import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SidebarTest {

    private final UUID id = UUID.randomUUID();
    private final TranslationStore.StringBased<MessageFormat> texts = TranslationStore.messageFormat(Key.key("test", "sidebar"));
    private final net.megavex.scoreboardlibrary.api.sidebar.Sidebar shown =
            mock(net.megavex.scoreboardlibrary.api.sidebar.Sidebar.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class, Answers.RETURNS_MOCKS);
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<JavaPlugin> plugins;

    @BeforeEach
    void setUp() {
        final Core core = mock(Core.class);
        final ScoreboardLibrary library = mock(ScoreboardLibrary.class);
        when(core.getScoreboardLibrary()).thenReturn(library);
        when(library.createSidebar()).thenReturn(shown);
        when(shown.maxLines()).thenReturn(15);
        plugins = mockStatic(JavaPlugin.class);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

        texts.register("test.sidebar.title", Locale.ENGLISH, new MessageFormat("Island"));
        texts.register("test.sidebar.title", Locale.FRENCH, new MessageFormat("Île"));
        GlobalTranslator.translator().addSource(texts);
    }

    @AfterEach
    void tearDown() {
        GlobalTranslator.translator().removeSource(texts);
        bukkit.close();
        plugins.close();
    }

    @Test
    @DisplayName("Each draw looks up who the player is now, and keeps nothing of the one the sidebar was made for")
    void eachDrawLooksUpThePlayer() {
        online(Locale.ENGLISH);
        new Sidebar(new Gamer(1L, id.toString()), SidebarComponent.staticLine(Component.translatable("test.sidebar.title")),
                SidebarType.GENERAL);
        final ArgumentCaptor<Runnable> draw = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskTimerAsynchronously(any(), draw.capture(), anyLong(), anyLong());

        draw.getValue().run();
        verify(shown).title(Component.text("Island"));

        online(Locale.FRENCH);
        draw.getValue().run();
        verify(shown).title(Component.text("Île"));
    }

    private void online(Locale locale) {
        final Player player = mock(Player.class);
        when(player.locale()).thenReturn(locale);
        when(player.isConnected()).thenReturn(true);
        when(shown.players()).thenReturn(List.of(player));
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
    }
}
