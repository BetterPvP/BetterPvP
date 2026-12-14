package me.mykindos.betterpvp.core.client.offlinemessages;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.offlinemessages.menu.OfflineMessagesMenu;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.description.Describable;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

@Singleton
public class OfflineMessagesHandler {
    private final Core plugin;
    private final OfflineMessagesRepository offlineMessagesRepository;

    @Inject
    OfflineMessagesHandler(Core plugin, OfflineMessagesRepository offlineMessagesRepository) {
        this.plugin = plugin;
        this.offlineMessagesRepository = offlineMessagesRepository;
    }

    /**
     * Handles a client logging in and sending them their offline messages
     *
     * @param client the client logging in
     * @param player the player logging in
     */
    public void onLogin(Client client, Player player) {
        offlineMessagesRepository.getNewOfflineMessagesForClient(client).thenAcceptAsync((offlineMessages) -> {
            if (offlineMessages.isEmpty()) return;

            UtilMessage.message(player, "core.prefix.offline", "core.client.offlinemessages.login",
                    Component.text(offlineMessages.size(), NamedTextColor.GREEN));
            for (int i = 0; i < 10; i++) {
                if (i >= offlineMessages.size()) break;
                offlineMessages.get(i).send();

            }
            Component additional = Component.empty().append(Component.text("To read all outstanding messages "))
                    .append(Component.text("Click Here", NamedTextColor.WHITE).decoration(TextDecoration.UNDERLINED, true).clickEvent(ClickEvent.callback(audience ->
                    {
                        Player runner = (Player) audience;
                        getOfflineMessagesMenu(runner.getName(), offlineMessages)
                                .show(runner);
                    }, ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES).build()))).appendSpace()
                    .append(Component.text(" or use "))
                    .append(Component.text("/offlinemessages <time> <unit>", NamedTextColor.YELLOW).clickEvent(ClickEvent.suggestCommand("/offlinemessages 7 d"))).appendSpace()
                    .append(Component.text("to retrieve past messages for the given time duration"));
            UtilMessage.message(player, "core.prefix.offline", additional);
        });


    }


    /**
     * Displays a menu of offline messages for a specific client that were sent after a specified time.
     * Retrieves messages asynchronously and shows them to the given player. If no messages are found
     * or an error occurs during retrieval, appropriate user messages are displayed instead.
     *
     * @param player the player to whom the messages menu should be displayed
     * @param client the client whose offline messages are to be retrieved
     * @param time   the timestamp after which messages are to be retrieved
     */
    public void showMenuForMessagesForClientAfterTime(Player player, Client client, long time) {

        offlineMessagesRepository.getOfflineMessagesForClient(client.getId(), time).whenComplete((messages, throwable) -> {
            if (throwable != null) {
                UtilMessage.message(player, "core.prefix.offline", "core.client.offlinemessages.error");
                return;
            }

            if (messages.isEmpty()) {
                UtilMessage.message(player, "core.prefix.offline", "core.client.offlinemessages.none",
                        Component.text(client.getName(), NamedTextColor.GREEN),
                        Component.text(time, NamedTextColor.GREEN));
                return;
            }

            UtilServer.runTask(plugin, () -> {
                getOfflineMessagesMenu(client.getName(), messages).show(player);
            });
        });

    }

    /**
     * Creates the OfflineMessagesMenu comprising the OfflineMessages
     *
     * @param name     the name of the player this menu is about
     * @param messages the OfflineMessages
     * @return The OfflineMessageMenu
     */
    private OfflineMessagesMenu getOfflineMessagesMenu(String name, List<OfflineMessage> messages) {
        return new OfflineMessagesMenu(name + "'s Offline Messages", messages.stream()
                .map(Describable.class::cast).toList(), null);
    }

    /**
     * Store an OfflineMessage for the player
     *
     * @param id      the id of the player
     * @param action  the type of OfflineMessage this is
     * @param message the message, mini-message formatted
     * @param args    optional args
     */
    public void sendOfflineMessage(UUID id, OfflineMessage.Action action, String message, Object... args) {
        String finalMessage = String.format(message, args);
        OfflineMessage offlineMessage = new OfflineMessage(id, System.currentTimeMillis(), action, finalMessage);
        offlineMessagesRepository.save(offlineMessage);
    }

}
