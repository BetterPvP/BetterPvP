package me.mykindos.betterpvp.core.world.site.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.world.site.SiteExitService;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /leavesite} returns the executor to where they set out from.
 */
@Singleton
public class SiteLeaveCommand extends BrigadierCommand {

    private final SiteExitService exitService;

    @Inject
    public SiteLeaveCommand(ClientManager clientManager, @NotNull SiteExitService exitService) {
        super(clientManager, "leavesite", "core.command.leavesite.description");
        this.exitService = exitService;
        playerOnly(input -> exitService.leave(input.player()));
    }
}
