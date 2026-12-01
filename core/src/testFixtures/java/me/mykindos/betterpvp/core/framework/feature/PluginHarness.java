package me.mykindos.betterpvp.core.framework.feature;

import com.google.common.collect.Maps;
import com.google.inject.Guice;
import com.google.inject.Injector;
import jakarta.inject.Provider;
import lombok.AccessLevel;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerPropertyUpdateEvent;
import me.mykindos.betterpvp.core.client.properties.ClientPropertyUpdateEvent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.economy.ledger.DatabaseLedgerJournal;
import me.mykindos.betterpvp.core.framework.economy.ledger.InProcessLedger;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.FallbackItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemLoader;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.access.RestrictedAccess;
import me.mykindos.betterpvp.core.item.component.impl.durability.DurabilityComponentSerializer;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.component.serialization.impl.UUIDPropertySerializer;
import me.mykindos.betterpvp.core.item.model.VanillaItem;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.recipe.minecraft.MinecraftCraftingRecipeAdapter;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineHuman;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.reflections.Reflections;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Stream;

import static me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Boots one plugin's real Dagger component inside MockBukkit and enables its features the way the plugin does, so a
 * test can fire a Bukkit event and assert on the service it reaches.
 * <p>
 * The plugin sees a {@link CoreServices} whose database is a fresh embedded Postgres with core's and the plugin's
 * migrations, whose ledger is an {@link InProcessLedger} journalled to that database, and whose items are core's real
 * registry and factory. Every other service is a Mockito mock unless the test supplies its own. Clients come from
 * {@link #join(String)}.
 *
 * @param <P> the plugin
 * @param <C> the plugin's Dagger component
 */
@Getter
public final class PluginHarness<P extends BPvPPlugin, C> implements AutoCloseable {

    private final ServerMock server;
    private final P plugin;
    private final C component;
    private final CoreServices services;
    private final Database database;
    private final ClientManager clientManager;
    private final FeatureRegistry features;
    private final Map<UUID, Client> clients = new ConcurrentHashMap<>();
    @Getter(AccessLevel.NONE)
    private final Core core;
    @Getter(AccessLevel.NONE)
    private final MockedStatic<JavaPlugin> pluginLookups;
    @Getter(AccessLevel.NONE)
    private final Realm previousRealm;

    private static Set<Class<?>> coreItemTypes;

    private PluginHarness(@NotNull Builder<P> builder, @NotNull BiFunction<P, CoreServices, C> factory,
                          @NotNull Function<C, Map<Class<?>, Provider<Feature>>> featuresOf) {
        clearLeftoverServer();
        this.server = MockBukkit.mock();
        this.previousRealm = Core.getCurrentRealm();
        this.core = standInCore();
        this.pluginLookups = pluginLookups();
        try {
            this.database = TestPostgres.create(builder.migrations, builder.historyTable);
            // The server and season core's migrations seed, as Core's startup would pick
            database.getDslContext().execute("INSERT INTO realms (id, server, season) VALUES (1, 0, 0)");
            Core.setCurrentRealm(new Realm(1, new Server(0, "Champions"), new Season(0, "Legacy", LocalDate.now())));

            final Map<Class<?>, Object> known = new ConcurrentHashMap<>(builder.services);
            known.putIfAbsent(Database.class, database);
            known.putIfAbsent(Ledger.class, new InProcessLedger(new DatabaseLedgerJournal(database)));
            if (!known.containsKey(ItemFactory.class) || !known.containsKey(ItemRegistry.class)) {
                final Injector items = itemInjector();
                final ItemRegistry registry = awaitVanillaItems(items.getInstance(ItemRegistry.class));
                registerCoreItems(registry, items);
                known.putIfAbsent(ItemRegistry.class, registry);
                known.putIfAbsent(ItemFactory.class, items.getInstance(ItemFactory.class));
            }
            // Items build their access components from it, so it has to be real, over the harness's item registry
            known.computeIfAbsent(RestrictedAccess.class, type -> Guice.createInjector(binder -> binder
                            .bind(ItemRegistry.class).toInstance((ItemRegistry) known.get(ItemRegistry.class)))
                    .getInstance(RestrictedAccess.class));
            // Features register their items through it, so it has to be real, over the harness's item registry. The
            // recipe adapter is looked up first: the map can't be updated from inside its own computeIfAbsent
            final MinecraftCraftingRecipeAdapter recipeAdapter = (MinecraftCraftingRecipeAdapter)
                    known.computeIfAbsent(MinecraftCraftingRecipeAdapter.class, Mockito::mock);
            known.computeIfAbsent(ItemLoader.class, type -> Guice.createInjector(binder -> {
                binder.bind(ItemRegistry.class).toInstance((ItemRegistry) known.get(ItemRegistry.class));
                binder.bind(MinecraftCraftingRecipeAdapter.class).toInstance(recipeAdapter);
            }).getInstance(ItemLoader.class));
            this.clientManager = (ClientManager) known.computeIfAbsent(ClientManager.class, type -> onlineClients());
            this.services = proxy(CoreServices.class, known);

            when(core.getInjector()).thenReturn(proxy(Injector.class, known));
            // Core code that looks a service up through Core#getServices() gets the same instances
            when(core.getServices()).thenReturn(proxy(CoreComponent.class, known));
            this.plugin = load(builder.pluginClass);
            saveDefaultConfigs(plugin);
            TranslationService.registerGlobalTranslator();
            if (builder.translations != null) {
                TranslationService.registerBundle(plugin, builder.translations);
            }
            this.component = factory.apply(plugin, services);
            this.features = new FeatureRegistry(plugin,
                    new CommandLoader(plugin, services.commandManager(), services.clientManager()), services);
            final Map<Class<?>, Provider<Feature>> all = featuresOf.apply(component);
            features.enable(builder.only.isEmpty() ? all : Maps.filterKeys(all, builder.only::contains));
        } catch (RuntimeException | Error e) {
            MockBukkit.unmock();
            pluginLookups.close();
            Core.setCurrentRealm(previousRealm);
            throw e;
        }
    }

    public static <P extends BPvPPlugin> Builder<P> of(@NotNull Class<P> pluginClass) {
        return new Builder<>(pluginClass);
    }

    /**
     * A player who joins with a loaded client and a client row, as core's login would leave them.
     */
    public PlayerMock join(@NotNull String name) {
        final PlayerMock player = server.addPlayer(name);
        final String uuid = player.getUniqueId().toString();
        final long id = ID_GENERATOR.nextId();
        // Plugin tables point at the client row
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", id, uuid, name);
        final Client client = new Client(id, new HarnessGamer(id, uuid), uuid, name, Rank.PLAYER) {
            @Override
            public void onMapValueChanged(String key, Object newValue, Object oldValue) {
                UtilServer.runTask(plugin, () -> UtilServer.callEvent(new ClientPropertyUpdateEvent(this, key, newValue, oldValue)));
            }
        };
        clients.put(player.getUniqueId(), client);
        new ClientJoinEvent(client, player).callEvent();
        tick();
        return player;
    }

    /** Core's gamer announces property changes through the Core plugin, which the harness does not load. */
    private final class HarnessGamer extends Gamer {

        private HarnessGamer(long id, String uuid) {
            super(id, uuid);
        }

        @Override
        public void onMapValueChanged(String key, Object newValue, Object oldValue) {
            UtilServer.runTask(plugin, () -> UtilServer.callEvent(new GamerPropertyUpdateEvent(this, key, newValue, oldValue)));
        }

    }

    public Client client(@NotNull PlayerMock player) {
        return clients.get(player.getUniqueId());
    }

    /** Runs one tick and waits for the async tasks, so work a callback handed to the scheduler is done. */
    public void tick() {
        server.getScheduler().performOneTick();
        server.getScheduler().waitAsyncTasksFinished();
    }

    /** Runs ticks until {@code condition} holds, for work that finishes on another thread. */
    public void await(@NotNull BooleanSupplier condition) {
        final long deadline = System.currentTimeMillis() + 10_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("Gave up waiting after 10 seconds");
            }
            tick();
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        }
    }

    @Override
    public void close() {
        try {
            features.disable();
        } finally {
            MockBukkit.unmock();
            pluginLookups.close();
            Core.setCurrentRealm(previousRealm);
        }
    }

    /**
     * Core's item registry and factory. The registry has only the serializers that need nothing from the Core plugin,
     * and a provider keeps Guice from running the registry's own setup, which asks for them.
     */
    private static Injector itemInjector() {
        // MockBukkit fills its item data on first use and is not safe to do so from the threads that register core's
        // vanilla items in parallel, so each is built once here first
        for (Material material : Material.values()) {
            if (!material.isLegacy() && material.isItem() && !material.isAir()) {
                new VanillaItem(material, ItemRarity.COMMON);
            }
        }
        final ComponentSerializationRegistry serializers = new ComponentSerializationRegistry();
        serializers.register(new UUIDPropertySerializer());
        serializers.register(new DurabilityComponentSerializer());
        return Guice.createInjector(binder -> binder.bind(ComponentSerializationRegistry.class)
                .toProvider((com.google.inject.Provider<ComponentSerializationRegistry>) () -> serializers));
    }

    /** The registry adds the vanilla materials on a background thread as it is built. */
    private static ItemRegistry awaitVanillaItems(@NotNull ItemRegistry registry) {
        registry.getVanillaItems().orTimeout(30, TimeUnit.SECONDS).join();
        return registry;
    }

    /**
     * Core's own items, which plugins look up by class or key, as Core's item loader registers them. Items that need
     * more of Core than the harness has are left out.
     */
    private static void registerCoreItems(@NotNull ItemRegistry registry, @NotNull Injector items) {
        for (Class<?> type : coreItemTypes()) {
            if (Modifier.isAbstract(type.getModifiers())) {
                continue;
            }
            final NamespacedKey key = Objects.requireNonNull(NamespacedKey.fromString(type.getAnnotation(ItemKey.class).value()));
            final BaseItem item;
            try {
                item = (BaseItem) items.getInstance(type);
            } catch (RuntimeException | Error e) {
                // Built only on a real server
                continue;
            }
            final FallbackItem fallback = type.getAnnotation(FallbackItem.class);
            if (fallback == null) {
                registry.registerItem(key, item);
            } else {
                registry.registerFallbackItem(key, fallback.value(), item);
            }
        }
    }

    private static synchronized Set<Class<?>> coreItemTypes() {
        if (coreItemTypes == null) {
            coreItemTypes = new Reflections("me.mykindos.betterpvp.core").getTypesAnnotatedWith(ItemKey.class);
        }
        return coreItemTypes;
    }

    private ClientManager onlineClients() {
        final ClientManager manager = mock(ClientManager.class);
        final Function<UUID, Optional<Client>> byId = uuid -> Optional.ofNullable(uuid == null ? null : clients.get(uuid));
        final Function<String, Optional<Client>> byName = name -> clients.values().stream()
                .filter(client -> client.getName().equalsIgnoreCase(name)).findFirst();
        when(manager.search()).thenAnswer(invocation -> new SearchEngineBase<>(byId, byId, byName));
        // A command searching on a player's behalf, which tells them when nobody matches
        when(manager.search(any(CommandSender.class))).thenAnswer(invocation ->
                new SearchEngineHuman<>(invocation.getArgument(0), byId, byId, byName));
        return manager;
    }

    /**
     * Answers each method of {@code type} with the known object of its return type, or a mock made on first use. The
     * plugin's core services and Core's Guice injector, which some plugin classes still ask, share one set.
     */
    private static <T> T proxy(@NotNull Class<T> type, @NotNull Map<Class<?>, Object> known) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> switch (method.getName()) {
                    case "toString" -> "harness " + type.getSimpleName();
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    // The harness builds plugin objects through Dagger, so there are no members left to fill
                    case "injectMembers" -> null;
                    case "getInstance" -> known.computeIfAbsent((Class<?>) args[0], Mockito::mock);
                    default -> known.computeIfAbsent(method.getReturnType(), Mockito::mock);
                }));
    }

    /**
     * Loads the plugin without running its {@code onEnable}, which looks for Core, and marks it enabled so its
     * listeners can register. Where the plugin keeps Core, it gets the stand-in.
     */
    private P load(@NotNull Class<P> pluginClass) {
        final PluginDescriptionFile description = new PluginDescriptionFile(pluginClass.getSimpleName(), "test",
                pluginClass.getName());
        final P loaded = pluginClass.cast(server.getPluginManager().loadPlugin(pluginClass, description, new Object[0]));
        try {
            final Field enabled = JavaPlugin.class.getDeclaredField("isEnabled");
            enabled.setAccessible(true);
            enabled.setBoolean(loaded, true);
            for (Field field : pluginClass.getDeclaredFields()) {
                if (field.getType() == Core.class) {
                    field.setAccessible(true);
                    field.set(loaded, core);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not set up " + pluginClass.getSimpleName(), e);
        }
        return loaded;
    }

    /** Some tests set a mocked server of their own and leave it, and MockBukkit refuses to replace a server. */
    private static void clearLeftoverServer() {
        if (Bukkit.getServer() == null || Bukkit.getServer() instanceof ServerMock) {
            return;
        }
        try {
            final Field field = Bukkit.class.getDeclaredField("server");
            field.setAccessible(true);
            field.set(null, null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not clear the server another test left behind", e);
        }
    }

    /** Core for the code that schedules on it or asks it for its injector. Its injector is set once services exist. */
    private static Core standInCore() {
        final Core core = mock(Core.class);
        when(core.getName()).thenReturn("Core");
        when(core.namespace()).thenReturn("core");
        when(core.isEnabled()).thenReturn(true);
        return core;
    }

    /**
     * Answers {@link JavaPlugin#getPlugin} for Core and the plugin under test, which only works for classes a plugin
     * class loader loaded. Static mocks hold on the thread that made them, which is the one tests and events run on.
     */
    private MockedStatic<JavaPlugin> pluginLookups() {
        final MockedStatic<JavaPlugin> lookups = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        lookups.when(() -> JavaPlugin.getPlugin(Mockito.any())).thenAnswer(invocation -> {
            final Class<?> type = invocation.getArgument(0);
            if (type == Core.class) {
                return core;
            }
            if (plugin != null && type.isInstance(plugin)) {
                return plugin;
            }
            return invocation.callRealMethod();
        });
        return lookups;
    }

    /**
     * Copies the plugin's {@code configs} folder into its data folder, as its {@code onEnable} does. The plugin's own
     * copy reads its jar, and tests run from a classes folder.
     */
    private static void saveDefaultConfigs(@NotNull BPvPPlugin plugin) {
        final URL configs = plugin.getClass().getClassLoader().getResource("configs");
        if (configs == null) {
            return;
        }
        try (Stream<Path> files = Files.walk(Path.of(configs.toURI()))) {
            final Path source = Path.of(configs.toURI());
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                final Path target = plugin.getDataFolder().toPath().resolve(source.relativize(file).toString());
                Files.createDirectories(target.getParent());
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | URISyntaxException e) {
            throw new IllegalStateException("Could not copy the configs of " + plugin.getName(), e);
        }
    }

    public static final class Builder<P extends BPvPPlugin> {

        private final Class<P> pluginClass;
        private final Map<Class<?>, Object> services = new HashMap<>();
        private String migrations;
        private String historyTable;
        private String translations;
        private final Set<Class<?>> only = new HashSet<>();

        private Builder(@NotNull Class<P> pluginClass) {
            this.pluginClass = pluginClass;
        }

        /** The plugin's own Flyway migrations, applied after core's, as its {@code onEnable} does. */
        public Builder<P> migrations(@NotNull String location, @NotNull String historyTable) {
            this.migrations = location;
            this.historyTable = historyTable;
            return this;
        }

        /** The plugin's translation bundle, such as {@code translations.shops}. */
        public Builder<P> translations(@NotNull String bundle) {
            this.translations = bundle;
            return this;
        }

        /** Enables only these features, as a server whose role leaves the others out would. */
        public Builder<P> only(@NotNull Class<?>... featureTypes) {
            only.addAll(List.of(featureTypes));
            return this;
        }

        /** Hands the plugin this instance instead of the default for {@code type}. */
        public <T> Builder<P> service(@NotNull Class<T> type, @NotNull T instance) {
            services.put(type, instance);
            return this;
        }

        public <C> PluginHarness<P, C> boot(@NotNull BiFunction<P, CoreServices, C> factory,
                                            @NotNull Function<C, Map<Class<?>, Provider<Feature>>> features) {
            return new PluginHarness<>(this, factory, features);
        }

    }

}
