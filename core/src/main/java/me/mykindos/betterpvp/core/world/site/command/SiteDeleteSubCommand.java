package me.mykindos.betterpvp.core.world.site.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.Optional;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /site delete <id> [force]} destroys an instance and its world. Without {@code force} it refuses one that
 * still has occupants.
 */
@Singleton
@BrigadierSubCommand(SiteCommand.class)
public class SiteDeleteSubCommand extends BrigadierCommand {

    private final CommandArgument<String> id;

    private final SiteInstances instances;

    @Inject
    public SiteDeleteSubCommand(ClientManager clientManager, @NotNull SiteInstances instances) {
        super(clientManager, "delete", "core.command.site.delete.description");
        this.instances = instances;
        this.id = SiteIds.argument(instances);
        anySender(input -> delete(input, false), id);
        anySender(input -> delete(input, true), id, literal("force"));
    }

    private void delete(CommandInput input, boolean force) {
        final CommandSender sender = input.sender();
        final Optional<SiteInstance> found = SiteIds.resolve(sender, instances, input.get(id));
        if (found.isEmpty()) {
            return;
        }
        final SiteInstance instance = found.get();
        if (!force && !instance.isEmpty()) {
            UtilMessage.message(sender, "core.prefix.sites", Translations.component("core.command.site.occupied",
                    Component.text(instance.getOccupants().size(), NamedTextColor.YELLOW)).color(NamedTextColor.RED));
            return;
        }
        instances.release(instance.getId(), force).thenRun(() ->
                UtilMessage.message(sender, "core.prefix.sites", Translations.component("core.command.site.released",
                        Component.text(instance.getShortId(), NamedTextColor.YELLOW)).color(NamedTextColor.GREEN)));
    }
}
