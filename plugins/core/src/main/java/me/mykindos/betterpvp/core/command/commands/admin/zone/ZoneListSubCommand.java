package me.mykindos.betterpvp.core.command.commands.admin.zone;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * {@code /zone list [namespace]} — lists every registered zone (including provider-sourced ones such as clan
 * territories via {@link ZoneManager#getAllZones()}), grouped by key namespace. Namespaces with more than
 * {@link #FOLD_THRESHOLD} zones collapse to a single count line; pass a namespace to expand just that group.
 */
@Singleton
public class ZoneListSubCommand extends Command {

    /** Above this many zones in a namespace, the group is folded to a count line unless explicitly expanded. */
    private static final int FOLD_THRESHOLD = 10;
    private static final String NAMESPACE = "NAMESPACE";

    private final ZoneManager zoneManager;

    @Inject
    ZoneListSubCommand(ZoneManager zoneManager) {
        this.zoneManager = zoneManager;
    }

    @Override
    public String getName() {
        return "list";
    }

    @Override
    public String getDescription() {
        return "core.command.zone.list.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        final String filter = args.length > 0 ? args[0].toLowerCase() : null;

        final Map<String, List<Zone>> byNamespace = new TreeMap<>();
        for (Zone zone : zoneManager.getAllZones()) {
            byNamespace.computeIfAbsent(zone.getKey().namespace(), ns -> new ArrayList<>()).add(zone);
        }

        if (byNamespace.isEmpty()) {
            UtilMessage.message(player, ZoneCommand.PREFIX, "core.command.zone.list.none");
            return;
        }

        if (filter != null && !byNamespace.containsKey(filter)) {
            ZoneCommand.error(player, "core.command.zone.list.namespace_empty", filter);
            return;
        }

        final int total = byNamespace.values().stream().mapToInt(List::size).sum();
        Component summary = Translations.component("core.command.zone.list.summary",
                Component.text(total, NamedTextColor.YELLOW), Component.text(byNamespace.size(), NamedTextColor.YELLOW));
        if (filter != null) {
            summary = summary.append(Component.space())
                    .append(Translations.component("core.command.zone.list.filtered", Component.text(filter)));
        }
        UtilMessage.message(player, ZoneCommand.PREFIX, summary);

        for (Map.Entry<String, List<Zone>> entry : byNamespace.entrySet()) {
            final String namespace = entry.getKey();
            if (filter != null && !namespace.equals(filter)) {
                continue;
            }

            final List<Zone> zones = entry.getValue();
            if (filter == null && zones.size() > FOLD_THRESHOLD) {
                UtilMessage.message(player, ZoneCommand.PREFIX, "core.command.zone.list.folded",
                        Component.text(namespace, NamedTextColor.AQUA), Component.text(zones.size()), Component.text(namespace));
                continue;
            }

            UtilMessage.message(player, ZoneCommand.PREFIX, Component.text(namespace, NamedTextColor.AQUA)
                    .append(Component.text(" (" + zones.size() + ")", NamedTextColor.GRAY)));
            zones.sort(Comparator.comparing(zone -> zone.getKey().value()));
            for (Zone zone : zones) {
                final String tags = zone.getTags().isEmpty() ? "" : " " + zone.getTags();
                final String world = zone.getWorld() != null ? " (" + zone.getWorld().getName() + ")" : "";
                UtilMessage.message(player, ZoneCommand.PREFIX, Component.text("  ")
                        .append(zone.isDiscoverable() ? Component.text("✦ ", NamedTextColor.GOLD) : Component.empty())
                        .append(Component.text(zone.getKey().value(), NamedTextColor.WHITE))
                        .append(Component.text(" " + plain(zone.getDisplayName()), NamedTextColor.GRAY))
                        .append(Component.text(tags + world, NamedTextColor.DARK_GRAY)));
            }
        }
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        final List<String> completions = new ArrayList<>();
        if (args.length == 0) {
            return completions;
        }
        if (NAMESPACE.equals(getArgumentType(args.length))) {
            final String arg = args[args.length - 1].toLowerCase();
            zoneManager.getAllZones().stream()
                    .map(zone -> zone.getKey().namespace())
                    .distinct()
                    .filter(namespace -> namespace.toLowerCase().startsWith(arg))
                    .forEach(completions::add);
        }
        return completions;
    }

    @Override
    public String getArgumentType(int argCount) {
        return argCount == 1 ? NAMESPACE : ArgumentType.NONE.name();
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
