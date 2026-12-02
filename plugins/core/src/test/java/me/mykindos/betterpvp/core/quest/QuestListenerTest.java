package me.mykindos.betterpvp.core.quest;

import me.mykindos.betterpvp.core.combat.events.KillContributionEvent;
import me.mykindos.betterpvp.core.components.professions.PlayerProgressionExperienceEvent;
import me.mykindos.betterpvp.core.quest.model.PrimitiveData;
import me.mykindos.betterpvp.core.world.zone.PlayerEnterZoneEvent;
import me.mykindos.betterpvp.core.world.zone.PlayerExitZoneEvent;
import me.mykindos.betterpvp.core.world.zone.Zone;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Gameplay events become quest triggers")
class QuestListenerTest {

    private final QuestManager manager = mock(QuestManager.class);
    private final QuestListener listener = new QuestListener(manager);
    private final Player player = mock(Player.class);

    @Test
    @DisplayName("quests load once on the first tick, and on each join, and unload on quit")
    void questsLoadAndUnload() {
        final UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);

        listener.loadOnce();
        listener.loadOnce();
        listener.onJoin(mockEvent(PlayerJoinEvent.class));
        listener.onQuit(mockEvent(PlayerQuitEvent.class));

        verify(manager, times(1)).loadAll();
        verify(manager).load(id);
        verify(manager).unload(id);
    }

    @Test
    @DisplayName("a kill counts for objectives naming the victim's type, any case, or naming none")
    void aKillMatchesTheVictimsType() {
        final Player victim = mock(Player.class);
        when(victim.getType()).thenReturn(EntityType.PLAYER);
        final KillContributionEvent event = mock(KillContributionEvent.class);
        when(event.getKiller()).thenReturn(player);
        when(event.getVictim()).thenReturn(victim);

        listener.onKill(event);

        final Predicate<PrimitiveData> matcher = captured("trigger.kill", 1);
        assertTrue(matcher.test(objective("entityType", "player")));
        assertTrue(matcher.test(objective("entityType", " ")));
        assertTrue(matcher.test(new PrimitiveData()));
        assertFalse(matcher.test(objective("entityType", "WOLF")));
    }

    @Test
    @DisplayName("a kill without a killer counts for nothing")
    void aKillWithoutAKillerIsIgnored() {
        listener.onKill(mock(KillContributionEvent.class));

        verify(manager, never()).recordEvent(any(), anyString(), any(), anyInt());
    }

    @Test
    @DisplayName("entering a zone fires both the enter and reach triggers, leaving fires exit")
    void zonesFireTheirTriggers() {
        final Zone zone = mock(Zone.class);
        when(zone.getKey()).thenReturn(Key.key("core", "harbour"));
        final PlayerEnterZoneEvent enter = mock(PlayerEnterZoneEvent.class);
        when(enter.getPlayer()).thenReturn(player);
        when(enter.getZone()).thenReturn(zone);
        final PlayerExitZoneEvent exit = mock(PlayerExitZoneEvent.class);
        when(exit.getPlayer()).thenReturn(player);
        when(exit.getZone()).thenReturn(zone);

        listener.onZoneEnter(enter);
        listener.onZoneExit(exit);

        assertTrue(captured("trigger.zone_enter", 1).test(objective("zone", "core:harbour")));
        assertFalse(captured("trigger.reach_location", 1).test(objective("zone", "core:keep")));
        assertTrue(captured("trigger.zone_exit", 1).test(objective("zone", "CORE:HARBOUR")));
    }

    @Test
    @DisplayName("profession experience counts its whole amount, at least one")
    void professionExperienceCountsItsAmount() {
        final PlayerProgressionExperienceEvent event = mock(PlayerProgressionExperienceEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getProfession()).thenReturn("Mining");
        when(event.getGainedExp()).thenReturn(12.7);
        listener.onProfessionXp(event);
        when(event.getGainedExp()).thenReturn(0.2);
        listener.onProfessionXp(event);

        assertTrue(captured("trigger.profession_xp", 12).test(objective("profession", "mining")));
        captured("trigger.profession_xp", 1);
    }

    @SuppressWarnings("unchecked")
    private Predicate<PrimitiveData> captured(String trigger, int amount) {
        final ArgumentCaptor<Predicate<PrimitiveData>> matcher = ArgumentCaptor.forClass(Predicate.class);
        verify(manager).recordEvent(eq(player), eq(trigger), matcher.capture(), eq(amount));
        return matcher.getValue();
    }

    private <T extends PlayerEvent> T mockEvent(Class<T> type) {
        final T event = mock(type);
        when(event.getPlayer()).thenReturn(player);
        return event;
    }

    private static PrimitiveData objective(String key, String value) {
        final PrimitiveData data = new PrimitiveData();
        data.getParams().putAll(Map.of(key, value));
        return data;
    }
}
