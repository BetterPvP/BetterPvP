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
import me.mykindos.betterpvp.buildmod.protocol.FindUploads;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.LoadUpload;
import me.mykindos.betterpvp.buildmod.protocol.OpenScreen;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.buildmod.protocol.StartUpload;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

/** Talks to the build mod of builders. A visitor's mod gets no answer, so it shows nothing. */
@Singleton
class ModMessages implements PluginMessageListener {

    private static final int PAGE = 50;

    private final BuildServerPlugin plugin;
    private final Builds builds;
    private final BuildEntrance entrance;
    private final UploadReceiver receiver;
    private final UploadLibrary library;
    private final Clipboards clipboards;
    private final Visits visits;

    @Inject
    ModMessages(BuildServerPlugin plugin, Builds builds, BuildEntrance entrance, UploadReceiver receiver,
                UploadLibrary library, Clipboards clipboards, Visits visits) {
        this.plugin = plugin;
        this.builds = builds;
        this.entrance = entrance;
        this.receiver = receiver;
        this.library = library;
        this.clipboards = clipboards;
        this.visits = visits;
    }

    void register() {
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, BuildModCodec.CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, BuildModCodec.CHANNEL, this);
        receiver.register();
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] bytes) {
        if (!Builders.isBuilder(player)) {
            return;
        }
        switch (BuildModCodec.decode(bytes).orElse(null)) {
            case Hello hello -> send(player, new Buttons(List.of(
                    button(player, Press.BUILDS, "minecraft:grass_block", "buildserver.button.builds"),
                    button(player, Press.UPLOADS, "minecraft:chest", "buildserver.button.uploads"),
                    // The proxies answer this one
                    button(player, Press.LEAVE, "minecraft:oak_door", "buildserver.button.leave"))));
            case Press press when Press.BUILDS.equals(press.getAction()) -> send(player, new OpenScreen(OpenScreen.BUILDS));
            case Press press when Press.UPLOADS.equals(press.getAction()) -> send(player, new OpenScreen(OpenScreen.UPLOADS));
            case FindBuilds find when find.getSearch() != null -> find(player, find.getSearch(), Math.max(0, find.getOffset()));
            case EnterBuild enter when enter.getName() != null -> entrance.open(player, enter.getName());
            case CreateBuild create when create.getName() != null -> entrance.create(player, create.getName(), create.getFrom());
            case FindUploads find -> findUploads(player);
            case StartUpload start when start.getName() != null -> receiver.start(player, start);
            case LoadUpload load when load.getId() != null -> Upload.of(load.getId()).ifPresent(upload -> open(player, upload));
            case null, default -> { }
        }
    }

    private void open(Player player, Upload upload) {
        if (upload.isWorld()) {
            visits.visit(player, upload);
        } else {
            clipboards.load(player, upload);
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

    private void findUploads(Player player) {
        library.list().whenComplete((uploads, error) -> {
            if (error == null) {
                send(player, new Uploads(uploads.stream().map(Upload::toMessage).toList()));
            } else {
                plugin.getSLF4JLogger().error("Could not read the list of uploads", error);
                player.sendMessage(Component.translatable("buildserver.upload.list-failed", NamedTextColor.RED));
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
        send(plugin, player, message);
    }

    static void send(BuildServerPlugin plugin, Player player, Object message) {
        player.sendPluginMessage(plugin, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
    }

    private static Buttons.Button button(Player player, String action, String icon, String label) {
        return new Buttons.Button(action, icon, BuildTranslations.plain(player, Component.translatable(label)));
    }
}
