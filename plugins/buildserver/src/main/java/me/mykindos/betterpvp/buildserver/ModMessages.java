package me.mykindos.betterpvp.buildserver;

import dev.brauw.mapper.session.event.RegionsSavedEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.AimModel;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.BuildPicture;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Center;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.CreatePlot;
import me.mykindos.betterpvp.buildmod.protocol.DatapointTypeList;
import me.mykindos.betterpvp.buildmod.protocol.DeleteUpload;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.EnterStructure;
import me.mykindos.betterpvp.buildmod.protocol.FindAnimations;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import me.mykindos.betterpvp.buildmod.protocol.FindChoices;
import me.mykindos.betterpvp.buildmod.protocol.FindDatapoints;
import me.mykindos.betterpvp.buildmod.protocol.FindEffects;
import me.mykindos.betterpvp.buildmod.protocol.FindModelMotion;
import me.mykindos.betterpvp.buildmod.protocol.FindPicture;
import me.mykindos.betterpvp.buildmod.protocol.FindStructureBlocks;
import me.mykindos.betterpvp.buildmod.protocol.FindStructures;
import me.mykindos.betterpvp.buildmod.protocol.FindUploads;
import me.mykindos.betterpvp.buildmod.protocol.GoTo;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.HideModels;
import me.mykindos.betterpvp.buildmod.protocol.LoadUpload;
import me.mykindos.betterpvp.buildmod.protocol.ModelAnimations;
import me.mykindos.betterpvp.buildmod.protocol.Noclip;
import me.mykindos.betterpvp.buildmod.protocol.OpenScreen;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.buildmod.protocol.PublishBuild;
import me.mykindos.betterpvp.buildmod.protocol.PublishStructures;
import me.mykindos.betterpvp.buildmod.protocol.PutDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.RemoveDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.ResizePlot;
import me.mykindos.betterpvp.buildmod.protocol.StartUpload;
import me.mykindos.betterpvp.buildmod.protocol.TurnIntoModels;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;

/** Talks to the build mod of builders. A visitor's mod gets no answer, so it shows nothing. */
@Singleton
class ModMessages implements PluginMessageListener, Listener {

    private static final int PAGE = 50;

    private final BuildServerPlugin plugin;
    private final Builds builds;
    private final LivePlaces live;
    private final BuildEntrance entrance;
    private final UploadReceiver receiver;
    private final UploadLibrary library;
    private final Clipboards clipboards;
    private final Visits visits;
    private final Publisher publisher;
    private final StructureWorlds structures;
    private final StructureList structureList;
    private final StructurePublisher structurePublisher;
    private final PlotEditor plotEditor;
    private final DatapointCatalog datapointCatalog;
    private final DatapointEditor datapoints;
    private final PropertyValues values;
    private final Movement movement;
    private final PlacedModels models;
    private final StructurePreviews previews;
    private final ModelPreviews modelPreviews;
    private final BuildRecords records;

    @Inject
    ModMessages(BuildServerPlugin plugin, Builds builds, LivePlaces live, BuildEntrance entrance, UploadReceiver receiver,
                UploadLibrary library, Clipboards clipboards, Visits visits, Publisher publisher,
                StructureWorlds structures, StructureList structureList, StructurePublisher structurePublisher,
                PlotEditor plotEditor, DatapointCatalog datapointCatalog, DatapointEditor datapoints, PropertyValues values,
                Movement movement, PlacedModels models, StructurePreviews previews, ModelPreviews modelPreviews, BuildRecords records) {
        this.plugin = plugin;
        this.builds = builds;
        this.live = live;
        this.entrance = entrance;
        this.receiver = receiver;
        this.library = library;
        this.clipboards = clipboards;
        this.visits = visits;
        this.publisher = publisher;
        this.structures = structures;
        this.structureList = structureList;
        this.structurePublisher = structurePublisher;
        this.plotEditor = plotEditor;
        this.datapointCatalog = datapointCatalog;
        this.datapoints = datapoints;
        this.values = values;
        this.movement = movement;
        this.models = models;
        this.previews = previews;
        this.modelPreviews = modelPreviews;
        this.records = records;
    }

    void register() {
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, BuildModCodec.CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, BuildModCodec.CHANNEL, this);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        receiver.register();
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] bytes) {
        if (!Builders.isBuilder(player)) {
            return;
        }
        switch (BuildModCodec.decode(bytes).orElse(null)) {
            case Hello hello -> {
                send(player, new DatapointTypeList(datapointCatalog.getTypes()));
                datapoints.show(player);
                sendButtons(player);
                records.visited(player.getWorld());
            }
            case FindDatapoints find -> datapoints.show(player);
            case PutDatapoint put -> datapoints.put(player, put);
            case AimModel aim -> models.aim(player, aim);
            case HideModels hide -> models.hide(player, hide.isHidden());
            case FindAnimations find when find.getModel() != null -> send(player, new ModelAnimations(find.getModel(), models.animationsOf(find.getModel())));
            case FindModelMotion find when find.getModel() != null -> modelPreviews.send(player, find.getModel(), find.getAnimation());
            case FindEffects find -> modelPreviews.sendEffects(player);
            case FindStructureBlocks find when find.getStructure() != null -> previews.send(player, find.getStructure());
            case TurnIntoModels turn -> datapoints.turnIntoModels(player, turn.getId());
            case RemoveDatapoint remove -> datapoints.remove(player, remove.getId());
            case FindChoices find when find.getSearch() != null -> send(player, values.find(find));
            case GoTo go when go.getId() != null -> movement.goTo(player, go.getId());
            case Center center -> movement.center(player, center);
            case Noclip noclip -> movement.switchNoclip(player, noclip.isOn());
            case Press press when Press.STRUCTURES.equals(press.getAction()) || Press.PUBLISH.equals(press.getAction()) && structures.find(player.getWorld()).isPresent() ->
                    send(player, new OpenScreen(OpenScreen.STRUCTURES));
            case Press press when Press.PUBLISH.equals(press.getAction()) && publisher.canPublish(player) -> publisher.offer(player);
            case FindStructures find -> structureList.send(player);
            case EnterStructure enter when enter.getId() != null -> structureList.enter(player, enter.getId());
            case CreatePlot create when create.getName() != null && create.getGroup() != null -> plotEditor.create(player, create.getName(), create.getGroup());
            case ResizePlot resize when resize.getId() != null && resize.getSide() != null -> plotEditor.resize(player, resize);
            case PublishStructures publish when publisher.canPublish(player) -> structurePublisher.publish(player).thenRun(() -> structureList.send(player));
            case PublishBuild publish when publish.getBuild() != null && publisher.canPublish(player) && structures.find(player.getWorld()).isEmpty() ->
                    publisher.publish(player, publish);
            case Press press when Press.BUILDS.equals(press.getAction()) -> send(player, new OpenScreen(OpenScreen.BUILDS));
            case Press press when Press.UPLOADS.equals(press.getAction()) -> send(player, new OpenScreen(OpenScreen.UPLOADS));
            case Press press when Press.EDIT_HERE.equals(press.getAction()) && visits.uploadOf(player.getWorld()).isPresent() ->
                    send(player, new OpenScreen(OpenScreen.NEW_BUILD));
            case FindBuilds find when find.getSearch() != null -> find(player, find.getSearch(), Math.max(0, find.getOffset()));
            case BuildPicture picture -> records.keep(player, picture);
            case FindPicture find when find.getBuild() != null && records.pictureOf(find.getBuild()) != null -> send(player, records.pictureOf(find.getBuild()));
            case EnterBuild enter when enter.getName() != null -> entrance.open(player, enter.getName());
            case CreateBuild create when create.getName() != null -> entrance.create(player, create.getName(), create.getFrom());
            case FindUploads find -> findUploads(player);
            case StartUpload start when start.getName() != null -> receiver.start(player, start);
            case LoadUpload load when load.getId() != null -> Upload.of(load.getId()).ifPresent(upload -> open(player, upload));
            case DeleteUpload delete when delete.getId() != null && Builders.isLead(player) -> Upload.of(delete.getId()).ifPresent(upload -> delete(player, upload));
            case null, default -> { }
        }
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        final Player player = event.getPlayer();
        if (!Builders.isBuilder(player)) {
            return;
        }
        records.visited(event.getFrom());
        records.visited(player.getWorld());
        datapoints.show(player);
        // One button is only there in the world of a set of structures
        if (structures.find(player.getWorld()).isPresent() != structures.find(event.getFrom()).isPresent()) {
            sendButtons(player);
        }
    }

    /** Before {@link Autosave} saves it. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (Builders.isBuilder(event.getPlayer())) {
            records.visited(event.getPlayer().getWorld());
        }
    }

    /** Mapper's own save replaces the whole list. */
    @EventHandler
    public void onSaved(RegionsSavedEvent event) {
        datapoints.showAll(event.getWorld());
    }

    private void sendButtons(Player player) {
        send(player, new Buttons(Stream.of(
                // The mod turns Edit here off outside uploaded worlds
                structures.find(player.getWorld()).isPresent() ? button(player, Press.STRUCTURES, "minecraft:bricks", "buildserver.button.structures")
                        : button(player, Press.EDIT_HERE, "minecraft:brush", "buildserver.button.edit-here"),
                button(player, Press.BUILDS, "minecraft:grass_block", "buildserver.button.builds"),
                button(player, Press.UPLOADS, "minecraft:chest", "buildserver.button.uploads"),
                publisher.canPublish(player) ? button(player, Press.PUBLISH, "minecraft:beacon", "buildserver.button.publish") : null,
                // The proxies answer this one
                button(player, Press.LEAVE, "minecraft:oak_door", "buildserver.button.leave")).filter(Objects::nonNull).toList()));
        structureList.show(player);
    }

    private void open(Player player, Upload upload) {
        if (upload.isWorld()) {
            visits.visit(player, upload);
        } else {
            clipboards.load(player, upload);
        }
    }

    private void delete(Player player, Upload upload) {
        // A build made from it there needs it
        if (visits.isOpen(upload)) {
            player.sendMessage(Component.translatable("buildserver.upload.visited", NamedTextColor.RED, Component.text(upload.getName())));
            return;
        }
        library.remove(upload).whenComplete((done, error) -> {
            if (error == null) {
                findUploads(player);
            } else {
                plugin.getSLF4JLogger().error("Could not delete {}", upload.entry(), error);
                player.sendMessage(Component.translatable("buildserver.upload.delete-failed", NamedTextColor.RED, Component.text(upload.getName())));
            }
        });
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
                send(player, new Uploads(uploads.stream().map(Upload::toMessage).toList(), Builders.isLead(player)));
            } else {
                plugin.getSLF4JLogger().error("Could not read the list of uploads", error);
                player.sendMessage(Component.translatable("buildserver.upload.list-failed", NamedTextColor.RED));
            }
        });
    }

    /** What is live comes first, and then what was opened last. The names are in order already. */
    private BuildPage page(Player viewer, Collection<String> names, String search, int offset) {
        final String wanted = search.toLowerCase(Locale.ROOT);
        final Map<String, List<String>> people = plugin.getServer().getOnlinePlayers().stream()
                .filter(player -> BuildNames.of(player.getWorld()).isPresent())
                .collect(Collectors.groupingBy(player -> BuildNames.of(player.getWorld()).orElseThrow(),
                        Collectors.mapping(Player::getName, Collectors.toList())));
        final Set<String> isLive = live.getBuilds();
        final List<String> found = names.stream()
                .filter(name -> Stream.concat(Stream.of(name), people.getOrDefault(name, List.of()).stream()).anyMatch(text -> text.toLowerCase(Locale.ROOT).contains(wanted)))
                .sorted(Comparator.comparing((String name) -> !isLive.contains(name)).thenComparing(records::openedAt, Comparator.reverseOrder())).toList();
        return new BuildPage(search, offset, found.size(), (int) found.stream().filter(isLive::contains).count(), found.hashCode(), hereOf(viewer), found.stream().skip(offset).limit(PAGE)
                .map(name -> new BuildPage.Build(name, people.getOrDefault(name, List.of()), isLive.contains(name), structures.find(name).isPresent(), records.picturedAt(name)))
                .toList());
    }

    private String hereOf(Player player) {
        return visits.uploadOf(player.getWorld()).map(Upload::entry).or(() -> BuildNames.of(player.getWorld())).orElse(null);
    }

    private void send(Player player, Object message) {
        send(plugin, player, message);
    }

    static void send(BuildServerPlugin plugin, Player player, Object message) {
        player.sendPluginMessage(plugin, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
    }

    /** Tells every builder in a world. */
    static void sendAll(BuildServerPlugin plugin, World world, Object message) {
        world.getPlayers().stream().filter(Builders::isBuilder).forEach(player -> send(plugin, player, message));
    }

    private static Buttons.Button button(Player player, String action, String icon, String label) {
        return new Buttons.Button(action, icon, BuildTranslations.plain(player, Component.translatable(label)));
    }
}
