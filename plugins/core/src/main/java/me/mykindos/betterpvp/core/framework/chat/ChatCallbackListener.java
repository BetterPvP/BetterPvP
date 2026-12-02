package me.mykindos.betterpvp.core.framework.chat;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

@Singleton
public class ChatCallbackListener implements Listener {

    private final ChatCallbacks callbacks;

    @Inject
    ChatCallbackListener(@NotNull ChatCallbacks callbacks) {
        this.callbacks = callbacks;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.LOWEST)
    public void onChat(final ChatSentEvent event) {
        if (callbacks.execute(event.getPlayer(), event.getMessage())) {
            event.setCancelled(true);
        }
    }

}
