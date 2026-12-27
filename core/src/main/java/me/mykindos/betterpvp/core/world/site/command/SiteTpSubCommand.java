package me.mykindos.betterpvp.core.world.site.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.Optional;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /site tp <id>} teleports to an instance's world by id prefix.
 */
@Singleton
@BrigadierSubCommand(SiteCommand.class)
public class SiteTpSubCommand extends BrigadierCommand {

    private final CommandArgument<String> id;

    private final SiteInstances instances;

    @Inject
    public SiteTpSubCommand(ClientManager clientManager, @NotNull SiteInstances instances) {
        super(clientManager, "tp", "core.command.site.tp.description");
        this.instances = instances;
        this.id = SiteIds.argument(instances);
        playerOnly(this::run, id);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Optional<SiteInstance> found = SiteIds.resolve(player, instances, input.get(id));
        if (found.isEmpty()) {
            return;
        }
        final SiteInstance instance = found.get();
        final World world = Bukkit.getWorld(instance.getWorldName());
        if (world == null) {
            UtilMessage.message(player, "core.prefix.sites",
                    Translations.component("core.command.site.world-not-loaded").color(NamedTextColor.RED));
            return;
        }
        player.teleportAsync(world.getSpawnLocation());
        UtilMessage.message(player, "core.prefix.sites", Translations.component("core.command.site.teleported",
                Component.text(instance.getShortId(), NamedTextColor.YELLOW)).color(NamedTextColor.GREEN));
    }
}
