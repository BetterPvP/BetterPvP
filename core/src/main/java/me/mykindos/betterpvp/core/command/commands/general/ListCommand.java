package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator.LocatedPlayer;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.site.Presence;
import me.mykindos.betterpvp.core.world.site.Site;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lists everybody online, grouped by the site they are in.
 * <p>
 * Deliberately network-wide rather than presence-scoped: a player cannot see or speak to somebody on another site,
 * but knowing how busy the server is has never been something to hide.
 * <p>
 * For staff it lists everyone on every server, grouped by server label.
 */
@Singleton
@CustomLog
public class ListCommand extends Command {

    private final ClientManager clientManager;
    private final SiteRegistry registry;
    private final Presence presence;
    private final PlayerLocator locator;

    @Inject
    public ListCommand(ClientManager clientManager, SiteRegistry registry, Presence presence, PlayerLocator locator) {
        this.clientManager = clientManager;
        this.registry = registry;
        this.presence = presence;
        this.locator = locator;
    }

    @Override
    public String getName() {
        return "list";
    }

    @Override
    public String getDescription() {
        return "core.command.list.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (client.hasRank(Rank.HELPER)) {
            listNetwork(player);
            return;
        }

        UtilMessage.message(player, "core.prefix.list", "core.command.list.online_count",
                Component.text(clientManager.getOnline().size()));

        for (Site site : registry.all()) {
            final List<Player> present = presence.onSite(site);
            if (!present.isEmpty()) {
                UtilMessage.message(player, "core.prefix.list", "core.command.list.group",
                        site.getDisplayName(), names(present));
            }
        }

        final List<Player> elsewhere = presence.offSite();
        if (!elsewhere.isEmpty()) {
            UtilMessage.message(player, "core.prefix.list", "core.command.list.group",
                    Component.translatable("core.command.list.elsewhere"), names(elsewhere));
        }
    }

    private void listNetwork(Player player) {
        locator.locate().whenComplete((online, error) -> {
            if (error != null) {
                log.warn("Could not ask the network who is online", error).submit();
                UtilMessage.message(player, "core.prefix.list", "core.command.list.network_failed");
                return;
            }

            UtilMessage.message(player, "core.prefix.list", "core.command.list.network_count",
                    Component.text(online.size()));
            final Map<String, List<String>> byServer = new TreeMap<>();
            final List<String> moving = new ArrayList<>();
            for (LocatedPlayer entry : online) {
                final String name = entry.getWhereabouts().getName();
                if (entry.getLabel() == null) {
                    moving.add(name);
                } else {
                    byServer.computeIfAbsent(entry.getLabel(), label -> new ArrayList<>()).add(name);
                }
            }

            byServer.forEach((label, names) -> UtilMessage.message(player, "core.prefix.list",
                    "core.command.list.server_group", Component.text(label, NamedTextColor.GREEN),
                    Component.text(names.size()), plainNames(names)));
            if (!moving.isEmpty()) {
                UtilMessage.message(player, "core.prefix.list", "core.command.list.server_group",
                        Component.translatable("core.command.list.moving"), Component.text(moving.size()),
                        plainNames(moving));
            }
        });
    }

    private Component plainNames(List<String> names) {
        return Component.text(String.join(", ", names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList()),
                NamedTextColor.WHITE);
    }

    private Component names(List<Player> players) {
        final List<Component> names = new ArrayList<>();
        for (Player online : players) {
            final Client onlineClient = clientManager.search().online(online);
            names.add(Component.text(online.getName(), onlineClient.getRank().getColor()));
        }
        return Component.join(JoinConfiguration.separator(Component.text(", ", NamedTextColor.GRAY)), names);
    }
}
