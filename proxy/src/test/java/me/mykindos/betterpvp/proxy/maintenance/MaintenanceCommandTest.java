package me.mykindos.betterpvp.proxy.maintenance;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import com.velocitypowered.api.scheduler.Scheduler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Who may change maintenance and its lists, what each change writes, and who maintenance turns away. */
class MaintenanceCommandTest {

    private final ProxyServer proxy = mock(ProxyServer.class);
    private final MaintenanceStore store = mock(MaintenanceStore.class);
    private final MaintenanceState state = new MaintenanceState();
    private final MaintenanceCommand command = new MaintenanceCommand(new Object(), proxy, store, state,
            mock(Logger.class));

    @BeforeEach
    void runScheduledTasksAtOnce() {
        final Scheduler scheduler = mock(Scheduler.class);
        when(proxy.getScheduler()).thenReturn(scheduler);
        when(scheduler.buildTask(any(), any(Runnable.class))).thenAnswer(call -> {
            final Runnable task = call.getArgument(1);
            final Scheduler.TaskBuilder builder = mock(Scheduler.TaskBuilder.class);
            when(builder.schedule()).thenAnswer(scheduled -> {
                task.run();
                return mock(ScheduledTask.class);
            });
            return builder;
        });
    }

    @Test
    void anyoneCanSeeTheStatusWithBothLists() {
        final CommandSource source = source();
        state.setEnabled(true);
        state.add(MaintenanceList.STAFF, "Alice");

        command.execute(invocation(source));
        command.execute(invocation(source, "status"));

        final TranslatableComponent status = (TranslatableComponent) sent(source).getFirst();
        assertEquals("proxy.maintenance.status.on", status.key());
        assertEquals("alice", ((TextComponent) status.arguments().get(0).asComponent()).content());
        assertEquals("proxy.maintenance.nobody", key(status.arguments().get(1).asComponent()));
    }

    @Test
    void someoneWhoIsNotStaffCannotChangeAnything() throws IOException {
        final CommandSource source = source();

        command.execute(invocation(source, "on"));

        assertEquals(List.of("proxy.maintenance.no-permission"), keys(source));
        verify(store, never()).setEnabled(anyBoolean());
    }

    @Test
    void staffTurnMaintenanceOnAndOff() throws IOException {
        final CommandSource source = source("betterpvp.maintenance");

        command.execute(invocation(source, "ON"));
        command.execute(invocation(source, "off"));

        verify(store).setEnabled(true);
        verify(store).setEnabled(false);
        assertEquals(List.of("proxy.maintenance.on", "proxy.maintenance.off"), keys(source));
    }

    @Test
    void aPlayerOnTheStaffListIsStaffWithoutThePermission() throws IOException {
        final Player player = mock(Player.class);
        when(player.getUsername()).thenReturn("Alice");
        state.add(MaintenanceList.STAFF, "alice");

        command.execute(invocation(player, "on"));

        verify(store).setEnabled(true);
    }

    @Test
    void staffEditTheAllowListButOnlyTheStaffPermissionEditsTheStaffList() throws IOException {
        final CommandSource staff = source("betterpvp.maintenance");
        final CommandSource admin = source("betterpvp.maintenance", "betterpvp.maintenance.staff");

        command.execute(invocation(staff, "allow", "add", "Bob_1"));
        command.execute(invocation(staff, "allow", "remove", "Bob_1"));
        command.execute(invocation(staff, "staff", "add", "Carol"));
        command.execute(invocation(admin, "staff", "add", "Carol"));

        verify(store).add(MaintenanceList.ALLOW, "Bob_1");
        verify(store).remove(MaintenanceList.ALLOW, "Bob_1");
        verify(store).add(MaintenanceList.STAFF, "Carol");
        assertEquals(List.of("proxy.maintenance.allow.added", "proxy.maintenance.allow.removed",
                "proxy.maintenance.no-permission"), keys(staff));
        assertEquals(List.of("proxy.maintenance.staff.added"), keys(admin));
    }

    @Test
    void aBadListCommandOrNameShowsHowToUseIt() throws IOException {
        final CommandSource staff = source("betterpvp.maintenance");

        command.execute(invocation(staff, "allow", "add"));
        command.execute(invocation(staff, "allow", "give", "Bob"));
        command.execute(invocation(staff, "allow", "add", "no spaces!"));
        command.execute(invocation(staff, "reboot"));

        assertEquals(List.of("proxy.maintenance.usage", "proxy.maintenance.usage", "proxy.maintenance.invalid-name",
                "proxy.maintenance.usage"), keys(staff));
        verify(store, never()).add(any(), anyString());
    }

    @Test
    void aStoreThatCannotBeReachedSaysTheChangeFailed() throws IOException {
        final CommandSource staff = source("betterpvp.maintenance");
        doThrow(new IOException("NATS is down")).when(store).setEnabled(true);

        command.execute(invocation(staff, "on"));

        assertEquals(List.of("proxy.maintenance.failed"), keys(staff));
    }

    @Test
    void suggestionsFollowWhatIsTyped() {
        final Player online = mock(Player.class);
        when(online.getUsername()).thenReturn("Dave");
        when(proxy.getAllPlayers()).thenReturn(List.of(online));
        state.add(MaintenanceList.ALLOW, "erin");

        assertEquals(List.of("status", "on", "off", "allow", "staff"), command.suggest(invocation(source())));
        assertEquals(List.of("status", "staff"), command.suggest(invocation(source(), "s")));
        assertEquals(List.of("add", "remove"), command.suggest(invocation(source(), "allow", "")));
        assertEquals(List.of(), command.suggest(invocation(source(), "on", "")));
        assertEquals(List.of("erin"), command.suggest(invocation(source(), "allow", "remove", "")));
        assertEquals(List.of("Dave"), command.suggest(invocation(source(), "staff", "add", "d")));
        assertEquals(List.of(), command.suggest(invocation(source(), "nobody", "add", "")));
        assertEquals(List.of(), command.suggest(invocation(source(), "allow", "add", "x", "y")));
    }

    @Test
    void maintenanceTurnsAwayEveryoneButStaffAndAllowedPlayers() {
        final Player staff = player("Alice");
        final Player guest = player("Gus");
        when(proxy.getAllPlayers()).thenReturn(List.of(staff, guest));
        new MaintenanceListener(proxy, state);
        state.add(MaintenanceList.STAFF, "alice");

        state.setEnabled(true);

        verify(guest).disconnect(any());
        verify(staff, never()).disconnect(any());
        assertFalse(admitted("Gus"));
        assertTrue(admitted("ALICE"));
        state.setEnabled(false);
        assertTrue(admitted("Gus"));
    }

    private boolean admitted(String name) {
        final PreLoginEvent event = mock(PreLoginEvent.class);
        when(event.getUsername()).thenReturn(name);
        new MaintenanceListener(proxy, state).onPreLogin(event);
        final ArgumentCaptor<PreLoginEvent.PreLoginComponentResult> results =
                ArgumentCaptor.forClass(PreLoginEvent.PreLoginComponentResult.class);
        verify(event, atLeast(0)).setResult(results.capture());
        return results.getAllValues().isEmpty();
    }

    private static Player player(String name) {
        final Player player = mock(Player.class);
        when(player.getUsername()).thenReturn(name);
        return player;
    }

    private static CommandSource source(String... permissions) {
        final CommandSource source = mock(CommandSource.class);
        for (String permission : permissions) {
            when(source.hasPermission(permission)).thenReturn(true);
        }
        return source;
    }

    private static SimpleCommand.Invocation invocation(CommandSource source, String... arguments) {
        final SimpleCommand.Invocation invocation = mock(SimpleCommand.Invocation.class);
        when(invocation.source()).thenReturn(source);
        when(invocation.arguments()).thenReturn(arguments);
        return invocation;
    }

    private static List<Component> sent(CommandSource source) {
        final ArgumentCaptor<Component> messages = ArgumentCaptor.forClass(Component.class);
        verify(source, atLeast(0)).sendMessage(messages.capture());
        return messages.getAllValues();
    }

    private static List<String> keys(CommandSource source) {
        return sent(source).stream().map(MaintenanceCommandTest::key).toList();
    }

    private static String key(Component component) {
        return ((TranslatableComponent) component).key();
    }
}
