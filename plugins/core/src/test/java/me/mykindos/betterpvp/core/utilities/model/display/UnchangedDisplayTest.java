package me.mykindos.betterpvp.core.utilities.model.display;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.utilities.model.display.actionbar.ActionBar;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import me.mykindos.betterpvp.core.utilities.model.display.experience.ExperienceBar;
import me.mykindos.betterpvp.core.utilities.model.display.experience.ExperienceLevel;
import me.mykindos.betterpvp.core.utilities.model.display.experience.data.ExperienceBarData;
import me.mykindos.betterpvp.core.utilities.model.display.experience.data.ExperienceLevelData;
import me.mykindos.betterpvp.core.utilities.model.display.playerlist.PlayerList;
import me.mykindos.betterpvp.core.utilities.model.display.playerlist.PlayerListType;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Locale;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The displays are shown every tick, and a player only gets what differs from what they already see. */
class UnchangedDisplayTest {

    private final UUID id = UUID.randomUUID();
    private final Gamer gamer = new Gamer(1, id.toString());
    private MockedStatic<Bukkit> bukkit;
    private String text = "first";

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("An action bar is sent when it changes, and once a second so it doesn't fade out")
    void actionBar() throws InterruptedException {
        final Player player = joined(1, Locale.ENGLISH);
        final ActionBar bar = new ActionBar();
        bar.add(1, new PermanentComponent(ignored -> Component.text(text)));

        bar.show(gamer);
        bar.show(gamer);
        verify(player, times(1)).sendActionBar(any(Component.class));

        text = "second";
        bar.show(gamer);
        verify(player, times(2)).sendActionBar(any(Component.class));

        Thread.sleep(1_050);
        bar.show(gamer);
        verify(player, times(3)).sendActionBar(any(Component.class));
    }

    @Test
    @DisplayName("The tab list is sent when it changes, when the language does and when the player joins again")
    void tabList() {
        final Player player = joined(1, Locale.ENGLISH);
        final PlayerList list = new PlayerList();
        list.add(PlayerListType.HEADER, new PermanentComponent(ignored -> Component.text(text)));
        list.add(PlayerListType.FOOTER, new PermanentComponent(ignored -> null));

        list.show(gamer);
        list.show(gamer);
        verify(player, times(1)).sendPlayerListHeaderAndFooter(any(Component.class), any(Component.class));

        text = "second";
        list.show(gamer);
        verify(player, times(2)).sendPlayerListHeaderAndFooter(any(Component.class), any(Component.class));

        when(player.locale()).thenReturn(Locale.FRENCH);
        list.show(gamer);
        verify(player, times(3)).sendPlayerListHeaderAndFooter(any(Component.class), any(Component.class));

        final Player again = joined(2, Locale.FRENCH);
        list.show(gamer);
        verify(again).sendPlayerListHeaderAndFooter(any(Component.class), any(Component.class));
    }

    @Test
    @DisplayName("Experience is set only when it differs from what the player has")
    void experience() {
        final Player player = joined(1, Locale.ENGLISH);
        final ExperienceBar bar = new ExperienceBar();
        final ExperienceLevel level = new ExperienceLevel();

        bar.show(gamer);
        level.show(gamer);
        verify(player, never()).setExp(anyFloat());
        verify(player, never()).setLevel(anyInt());

        bar.add(1, new DisplayObject<>(ignored -> new ExperienceBarData(0.5f)));
        level.add(1, new DisplayObject<>(ignored -> new ExperienceLevelData(7)));
        bar.show(gamer);
        level.show(gamer);
        verify(player).setExp(0.5f);
        verify(player).setLevel(7);
    }

    private Player joined(int entityId, Locale locale) {
        final Player player = mock(Player.class);
        when(player.getEntityId()).thenReturn(entityId);
        when(player.locale()).thenReturn(locale);
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
        return player;
    }
}
