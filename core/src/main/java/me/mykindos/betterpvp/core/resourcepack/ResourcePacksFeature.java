package me.mykindos.betterpvp.core.resourcepack;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.resourcepack.commands.ReloadPacksCommand;
import me.mykindos.betterpvp.core.resourcepack.commands.ResendPacksCommand;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Sending players the current resource packs and swapping them when a new release lands, the glyphs that release
 * carries, and the commands that reload the packs and send them again.
 */
public final class ResourcePacksFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    ResourcePacksFeature(ResourcePackListener resourcePackListener,
            PackReleaseListener packReleaseListener,
            Glyphs glyphs,
            ReloadPacksCommand reloadPacksCommand,
            ResendPacksCommand resendPacksCommand) {
        this.listeners = List.of(resourcePackListener, packReleaseListener, glyphs);
        this.commands = List.of(reloadPacksCommand, resendPacksCommand);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
