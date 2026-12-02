package me.mykindos.betterpvp.core.framework.inviting;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.event.Listener;

@Singleton
public class InviteListener implements Listener {

    private final InviteHandler inviteHandler;

    @Inject
    InviteListener(InviteHandler inviteHandler) {
        this.inviteHandler = inviteHandler;
    }

    @UpdateEvent(delay = 5000)
    public void clearExpiredInvites(){
        inviteHandler.getInvites().removeIf(invite -> invite.getExpiry() <= System.currentTimeMillis());
    }
}
