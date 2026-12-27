package me.mykindos.betterpvp.core.world.site.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.site.Party;
import me.mykindos.betterpvp.core.world.site.Site;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /site create <site> [owner]} opens an instance without travelling to it.
 */
@Singleton
@BrigadierSubCommand(SiteCommand.class)
public class SiteCreateSubCommand extends BrigadierCommand {

    private final CommandArgument<String> site;
    private final CommandArgument<Long> owner = CommandArgument.of("owner", LongArgumentType::longArg);

    private final SiteRegistry registry;
    private final SiteInstances instances;

    @Inject
    public SiteCreateSubCommand(ClientManager clientManager, @NotNull SiteRegistry registry, @NotNull SiteInstances instances) {
        super(clientManager, "create", "core.command.site.create.description");
        this.registry = registry;
        this.instances = instances;
        this.site = CommandArgument.of("site", StringArgumentType::word)
                .suggests(source -> registry.all().stream()
                        .map(Site::getId));
        playerOnly(input -> create(input, null), site);
        playerOnly(input -> create(input, input.get(owner)), site, owner);
    }

    private void create(PlayerInput input, @Nullable Long owner) {
        final Player player = input.player();
        final String siteId = input.get(this.site);
        final Site site = registry.get(siteId).orElse(null);
        if (site == null) {
            UtilMessage.message(player, "core.prefix.sites", Translations.component("core.command.site.no-site",
                    Component.text(siteId, NamedTextColor.YELLOW)).color(NamedTextColor.RED));
            return;
        }
        final SiteKey key = owner != null ? site.keyFor(owner) : site.key();
        instances.locate(key, Party.solo(player.getUniqueId())).whenComplete((instance, ex) -> {
            if (ex != null) {
                UtilMessage.message(player, "core.prefix.sites", Translations.component("core.command.site.open-failed",
                        Component.text(String.valueOf(ex.getMessage()))).color(NamedTextColor.RED));
                return;
            }
            // Nobody is going there yet, so the reservation locating it made has to be handed back.
            instances.abandon(instance, Party.solo(player.getUniqueId()));
            UtilMessage.message(player, "core.prefix.sites", Translations.component("core.command.site.opened",
                    Component.text(instance.getShortId(), NamedTextColor.YELLOW),
                    Component.text(instance.getWorldName(), NamedTextColor.GRAY)).color(NamedTextColor.GREEN));
        });
    }
}
