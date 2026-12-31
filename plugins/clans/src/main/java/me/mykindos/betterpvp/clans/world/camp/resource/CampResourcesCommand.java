package me.mykindos.betterpvp.clans.world.camp.resource;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.stream.Stream;

/**
 * {@code /campresources <wood|stone|iron|all> <amount>}: sets what the camp the player stands in holds, even past what
 * its chests take.
 */
@Singleton
public class CampResourcesCommand extends Command {

    private static final String PREFIX = "clans.prefix.camp";
    private static final String ALL = "all";
    /** Demolishing drops all a camp holds past its capacity as items at once, so more than this could stall the server. */
    static final int MAX = 10_000;

    private final Camps camps;
    private final CampStore store;
    private final CampResources resources;

    @Inject
    CampResourcesCommand(@NotNull Camps camps, @NotNull CampStore store, @NotNull CampResources resources) {
        this.camps = camps;
        this.store = store;
        this.resources = resources;
    }

    @Override
    public String getName() {
        return "campresources";
    }

    @Override
    public String getDescription() {
        return "clans.command.camp-resources.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length != 2) {
            UtilMessage.message(player, PREFIX, "clans.command.camp-resources.usage");
            return;
        }

        final List<ResourceKind> kinds = args[0].equalsIgnoreCase(ALL) ? List.of(ResourceKind.values())
                : ResourceKind.byId(args[0]).stream().toList();
        if (kinds.isEmpty()) {
            UtilMessage.message(player, PREFIX, "clans.command.camp-resources.unknown",
                    Component.text(args[0], NamedTextColor.YELLOW));
            return;
        }

        final OptionalInt amount = amount(args[1]);
        if (amount.isEmpty()) {
            UtilMessage.message(player, PREFIX, "clans.command.camp-resources.bad-amount",
                    Component.text(args[1], NamedTextColor.YELLOW), Component.text(MAX, NamedTextColor.YELLOW));
            return;
        }

        final OptionalLong clan = camps.clanOf(player.getWorld());
        final Optional<Camp> camp = clan.isPresent() ? store.cached(clan.getAsLong()) : Optional.empty();
        if (camp.isEmpty()) {
            UtilMessage.message(player, PREFIX, "clans.command.camp-resources.not-in-camp");
            return;
        }

        final Map<ResourceKind, Integer> amounts = new EnumMap<>(ResourceKind.class);
        kinds.forEach(kind -> amounts.put(kind, amount.getAsInt()));
        resources.set(clan.getAsLong(), camp.get(), amounts);
        UtilMessage.message(player, PREFIX, "clans.command.camp-resources.set",
                ResourceKind.describe(amounts).color(NamedTextColor.YELLOW));
    }

    private static @NotNull OptionalInt amount(@NotNull String typed) {
        try {
            final int amount = Integer.parseInt(typed);
            return amount >= 0 && amount <= MAX ? OptionalInt.of(amount) : OptionalInt.empty();
        } catch (NumberFormatException exception) {
            return OptionalInt.empty();
        }
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        final Stream<String> options = switch (args.length) {
            case 1 -> Stream.concat(Arrays.stream(ResourceKind.values()).map(ResourceKind::id), Stream.of(ALL));
            case 2 -> Stream.of("0", "100", "1000", "10000");
            default -> Stream.empty();
        };
        return options.filter(option -> option.startsWith(args[args.length - 1].toLowerCase(Locale.ROOT))).toList();
    }
}
