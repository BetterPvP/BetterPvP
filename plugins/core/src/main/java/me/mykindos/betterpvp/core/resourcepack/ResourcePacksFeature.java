package me.mykindos.betterpvp.core.resourcepack;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.resourcepack.commands.ReloadPacksCommand;
import me.mykindos.betterpvp.core.resourcepack.commands.ResendPacksCommand;

/**
 * Sending players the current resource packs and swapping them when a new release lands, the glyphs that release
 * carries, and the commands that reload the packs and send them again.
 */
public final class ResourcePacksFeature extends BaseFeature {

    @Inject
    ResourcePacksFeature(ResourcePackListener resourcePackListener,
            PackReleaseListener packReleaseListener,
            Glyphs glyphs,
            ReloadPacksCommand reloadPacksCommand,
            ResendPacksCommand resendPacksCommand) {
        listen(resourcePackListener, packReleaseListener, glyphs);
        command(reloadPacksCommand, resendPacksCommand);
    }
}
