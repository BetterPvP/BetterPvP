package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.OpenScreen;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

/** Talks to the build mod of builders. A visitor's mod gets no answer, so it shows nothing. */
@Singleton
class ModMessages implements PluginMessageListener {

    private static final int PAGE = 50;

    private final BuildServerPlugin plugin;
    private final Builds builds;
    private final BuildEntrance entrance;

    @Inject
    ModMessages(BuildServerPlugin plugin, Builds builds, BuildEntrance entrance) {
        this.plugin = plugin;
        this.builds = builds;
        this.entrance = entrance;
    }

    void register() {
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, BuildModCodec.CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, BuildModCodec.CHANNEL, this);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] bytes) {
        if (!Builders.isBuilder(player)) {
            return;
        }
        switch (BuildModCodec.decode(bytes).orElse(null)) {
            case Hello hello -> send(player, new Buttons(List.of(
                    button(player, Press.BUILDS, "minecraft:grass_block", "buildserver.button.builds"),
                    // The proxies answer this one
                    button(player, Press.LEAVE, "minecraft:oak_door", "buildserver.button.leave"))));
            case Press press when Press.BUILDS.equals(press.getAction()) -> send(player, new OpenScreen(OpenScreen.BUILDS));
            case FindBuilds find when find.getSearch() != null -> find(player, find.getSearch(), Math.max(0, find.getOffset()));
            case EnterBuild enter when enter.getName() != null -> entrance.open(player, enter.getName());
            case CreateBuild create when create.getName() != null -> entrance.create(player, create.getName(), create.getFrom());
            case null, default -> { }
        }
    }

    private void find(Player player, String search, int offset) {
        builds.list().whenComplete((names, error) -> {
            if (error == null) {
                send(player, page(player, names, search, offset));
            } else {
                player.sendMessage(Component.translatable("buildserver.build.list-failed", NamedTextColor.RED));
            }
        });
    }

    private BuildPage page(Player viewer, Collection<String> names, String search, int offset) {
        final String wanted = search.toLowerCase(Locale.ROOT);
        final List<String> found = names.stream().filter(name -> name.toLowerCase(Locale.ROOT).contains(wanted)).toList();
        final Map<String, List<String>> people = plugin.getServer().getOnlinePlayers().stream()
                .filter(player -> BuildNames.of(player.getWorld()).isPresent())
                .collect(Collectors.groupingBy(player -> BuildNames.of(player.getWorld()).orElseThrow(),
                        Collectors.mapping(Player::getName, Collectors.toList())));
        return new BuildPage(search, offset, found.size(), BuildNames.of(viewer.getWorld()).orElse(null), found.stream().skip(offset).limit(PAGE)
                .map(name -> new BuildPage.Build(name, people.getOrDefault(name, List.of())))
                .toList());
    }

    private void send(Player player, Object message) {
        player.sendPluginMessage(plugin, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
    }

    private static Buttons.Button button(Player player, String action, String icon, String label) {
        return new Buttons.Button(action, icon, PlainTextComponentSerializer.plainText().serialize(
                GlobalTranslator.render(Component.translatable(label), player.locale())));
    }
}
