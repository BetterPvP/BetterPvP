package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Guice;
import com.google.inject.Injector;
import jakarta.inject.Provider;
import lombok.Getter;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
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
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.durability.DurabilityComponentSerializer;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.component.serialization.impl.UUIDPropertySerializer;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Function;

import static me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR;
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

    private PluginHarness(@NotNull Builder<P> builder, @NotNull BiFunction<P, CoreServices, C> factory,
                          @NotNull Function<C, Map<Class<?>, Provider<Feature>>> featuresOf) {
        this.server = MockBukkit.mock();
        this.database = TestPostgres.create(builder.migrations, builder.historyTable);

        final Map<Class<?>, Object> supplied = new HashMap<>(builder.services);
        supplied.putIfAbsent(Database.class, database);
        supplied.putIfAbsent(Ledger.class, new InProcessLedger(new DatabaseLedgerJournal(database)));
        if (!supplied.containsKey(ItemFactory.class) || !supplied.containsKey(ItemRegistry.class)) {
            final Injector items = itemInjector();
            supplied.putIfAbsent(ItemRegistry.class, awaitVanillaItems(items.getInstance(ItemRegistry.class)));
            supplied.putIfAbsent(ItemFactory.class, items.getInstance(ItemFactory.class));
        }
        this.clientManager = (ClientManager) supplied.computeIfAbsent(ClientManager.class, type -> onlineClients());
        this.services = fakeServices(supplied);

        this.plugin = load(builder.pluginClass);
        TranslationService.registerGlobalTranslator();
        if (builder.translations != null) {
            TranslationService.registerBundle(plugin, builder.translations);
        }
        this.component = factory.apply(plugin, services);
        this.features = new FeatureRegistry(plugin, new CommandLoader(plugin, services.commandManager()), services);
        features.enable(featuresOf.apply(component));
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
        clients.put(player.getUniqueId(), new Client(id, new HarnessGamer(id, uuid), uuid, name, Rank.PLAYER) {
            @Override
            public void onMapValueChanged(String key, Object newValue, Object oldValue) {
                UtilServer.runTask(plugin, () -> UtilServer.callEvent(new ClientPropertyUpdateEvent(this, key, newValue, oldValue)));
            }
        });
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

    /** Runs the main thread for one tick, so work a callback handed back to it happens. */
    public void tick() {
        server.getScheduler().performOneTick();
    }

    @Override
    public void close() {
        features.disable();
        MockBukkit.unmock();
    }

    /**
     * Core's item registry and factory. The registry has only the serializers that need nothing from the Core plugin,
     * and a provider keeps Guice from running the registry's own setup, which asks for them.
     */
    private static Injector itemInjector() {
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

    private ClientManager onlineClients() {
        final ClientManager manager = mock(ClientManager.class);
        when(manager.search()).thenAnswer(invocation -> new SearchEngineBase<Client>(
                uuid -> Optional.ofNullable(uuid == null ? null : clients.get(uuid)),
                uuid -> Optional.ofNullable(uuid == null ? null : clients.get(uuid)),
                name -> clients.values().stream().filter(client -> client.getName().equalsIgnoreCase(name)).findFirst()));
        return manager;
    }

    private static CoreServices fakeServices(@NotNull Map<Class<?>, Object> supplied) {
        final Map<Class<?>, Object> services = new ConcurrentHashMap<>(supplied);
        return (CoreServices) Proxy.newProxyInstance(CoreServices.class.getClassLoader(), new Class<?>[]{CoreServices.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "toString" -> "harness core services";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> services.computeIfAbsent(method.getReturnType(), type -> mock(type));
                });
    }

    /**
     * Loads the plugin without running its {@code onEnable}, which looks for Core, and marks it enabled so its
     * listeners can register.
     */
    private P load(@NotNull Class<P> pluginClass) {
        final PluginDescriptionFile description = new PluginDescriptionFile(pluginClass.getSimpleName(), "test",
                pluginClass.getName());
        final P loaded = pluginClass.cast(server.getPluginManager().loadPlugin(pluginClass, description, new Object[0]));
        try {
            final Field enabled = JavaPlugin.class.getDeclaredField("isEnabled");
            enabled.setAccessible(true);
            enabled.setBoolean(loaded, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not mark " + pluginClass.getSimpleName() + " enabled", e);
        }
        return loaded;
    }

    public static final class Builder<P extends BPvPPlugin> {

        private final Class<P> pluginClass;
        private final Map<Class<?>, Object> services = new HashMap<>();
        private String migrations;
        private String historyTable;
        private String translations;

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
