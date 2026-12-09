package me.mykindos.betterpvp.core.client.repository;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import com.github.benmanes.caffeine.cache.Scheduler;
import com.github.benmanes.caffeine.cache.Ticker;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.events.AsyncClientLoadEvent;
import me.mykindos.betterpvp.core.client.events.AsyncClientPreLoadEvent;
import me.mykindos.betterpvp.core.client.events.ClientUnloadEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.network.PlayerChange;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlush;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.playerstate.session.PlayerWriteChain;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.manager.PlayerManager;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Singleton
@CustomLog
public class ClientManager extends PlayerManager<Client> implements PlayerDataFlush {

    public static final long TIME_TO_LIVE = TimeUnit.MINUTES.toMillis(5);
    private static final ExecutorService executor = Executors.newCachedThreadPool();
    /**
     * A thread-safe cache used to store {@link Client} objects associated with their unique {@link UUID}s.
     * <p>
     * The `store` variable acts as the main storage facility for managing active and cached clients
     * in the `ClientManager`. This cache relies on a defined expiration policy to manage client lifecycle,
     **/
    private final Cache<UUID, Client> store; // supposedly thread-safe?

    /**
     * Provides a SQL-based data access layer for managing client-related information.
     * This layer is used for executing SQL queries and interacting with the database to
     * perform operations such as loading, storing, and updating client data.
     * <p>
     * It is a core component of the Client
     */
    @Getter
    private final ClientSQLLayer sqlLayer;

    private final ClientLoads loads;
    private final ClientWrites writes;
    private final PlayerChanges changes;

    private final PlayerWriteChain writeChain = new PlayerWriteChain();
    /** How many times each player has been loaded online, so an old quit can tell it is old. */
    private final Map<UUID, Long> sessions = new ConcurrentHashMap<>();

    /** The save version above every save of the lease this server holds each player under, for as long as it does. */
    private final Map<UUID, Long> ceilings = new ConcurrentHashMap<>();
    /**
     * The ceilings of players this server has released, kept for a while so a write queued late still carries one and
     * loses to the next owner's fence.
     */
    private final Cache<UUID, Long> releasedCeilings;

    @Inject
    ClientManager(Core plugin, ClientSQLLayer sqlLayer, ClientLoads loads, ClientWrites writes, PlayerChanges changes,
                  PlayerDataFlushes flushes) {
        this(plugin, sqlLayer, loads, writes, changes, flushes, Ticker.systemTicker());
    }

    /** @param ticker the time fences are aged by */
    ClientManager(Core plugin, ClientSQLLayer sqlLayer, ClientLoads loads, ClientWrites writes, PlayerChanges changes,
                  PlayerDataFlushes flushes, Ticker ticker) {
        super(plugin);
        this.releasedCeilings = Caffeine.newBuilder().ticker(ticker).expireAfterWrite(10, TimeUnit.MINUTES).build();
        this.sqlLayer = sqlLayer;
        this.loads = loads;
        this.writes = writes;
        this.changes = changes;
        flushes.register(this);
        this.store = Caffeine.newBuilder()
                .scheduler(Scheduler.systemScheduler())
                .expireAfter(new ClientExpiry<>())
                .removalListener((final UUID uuid, final Client client, final RemovalCause cause) -> {
                    Bukkit.getScheduler().runTask(plugin, () -> UtilServer.callEvent(new ClientUnloadEvent(client)));

                    // Only announce the client was unloaded if it expired or was removed forcefully, not replaced.
                    // It won't be removed by size because we didn't set a maximum size.
                    if (client.isLoaded() && (cause == RemovalCause.EXPIRED || cause == RemovalCause.EXPLICIT || cause == RemovalCause.COLLECTED)) {
                        log.info(UNLOAD_ENTITY_FORMAT, client.getName()).submit();
                    }
                })
                .build();
    }

    /**
     *
     */
    public void sendMessageToRank(String prefix, Component message, Rank rank) {
        List<Client> clients = this.getOnline().stream().filter(client -> client.hasRank(rank)).toList();
        clients.forEach(client -> {
            final Player player = client.getGamer().getPlayer();
            if (player != null) {
                UtilMessage.message(player, prefix, message);
            }
        });
    }

    public Collection<Player> getPlayersOfRank(Rank rank) {
        return this.getOnline().stream().filter(client -> client.hasRank(rank))
                .map(client -> client.getGamer().getPlayer())
                .collect(Collectors.toSet());
    }

    /**
     * Stores a new client asynchronously, updates its status, and triggers related events.
     * <p>
     * The method ensures that if a client with the same UUID is already loaded,
     * new data is merged into the existing client while retaining its state.
     * The client information is persisted in storage, and relevant events
     * are dispatched to notify other parts of the system about both the pre
     */
    private CompletableFuture<Void> storeNewClient(Client client, final boolean online) {

        return CompletableFuture.runAsync(() -> {
            // If applicable, the client is removed after CLIENT_EXPIRY_TIME milliseconds.
            //
            // If there is another client loaded previously for the same UUID, the new client
            // is voided, but the new data is copied to the existing one. The expiration status
            // will be inherited from the previously loaded client.

            // If we already have a client loaded for this same id, we update it with the new data
            // to not break any references to the older client in the code.
            client.setOnline(online);

            // Adding into storage because no existing client was present.
            UtilServer.callEvent(new AsyncClientPreLoadEvent(client)); // Call event after a client is loaded
            load(client);

            // Executing our success callback
            UtilServer.callEvent(new AsyncClientLoadEvent(client)); // Call event after a client is loaded
            log.info("Loading offline client {} ({})", client.getName(), client.getUniqueId().toString()).submit();

        }).exceptionally(throwable -> {
            log.error("Failed to store new client", throwable).submit();
            return null;
        }); // Block until above operation is complete


    }

    /**
     * Loads the provided client entity into the internal store. The client is identified
     * by its unique ID, which is used as the key to store the entity.
     *
     * @param entity the Client object to be loaded into the store; must contain
     */
    @Override
    public void load(Client entity) {
        this.store.put(entity.getUniqueId(), entity);
    }

    /**
     * Unloads the given client by invalidating the client's unique ID in the local store cache.
     * <p>
     * The client will only be unloaded if the player is offline.
     *
     * @param client the client instance to unload
     */
    @Override
    public void unload(final Client client) {
        if (Bukkit.getPlayer(client.getUniqueId()) != null) {
            return;
        }

        this.store.invalidate(client.getUniqueId());
    }

    /** The player's current online load. Each load for a joining player starts a new one. */
    public long session(@NotNull UUID uuid) {
        return sessions.getOrDefault(uuid, 0L);
    }

    /**
     * Unloads the client a quit left behind, unless the player has been loaded again since {@code session}, as a quick
     * relog does while the quit's writes are still landing.
     */
    public void unload(@NotNull Client client, long session) {
        final UUID id = client.getUniqueId();
        if (session(id) != session) {
            return;
        }
        unload(client);
        // Any join since would have counted up, and no quit older than this one is still waiting, so a later join
        // can count from zero again
        sessions.remove(id, session);
    }

    /**
     * Loads a Client to be online and stores it if it is not already loaded.
     * After function completes, the client will be stored in the cache.
     *
     * @param uuid the unique identifier of the client to load
     * @param name the name of the client to load
     * @return a CompletableFuture that will complete with an Optional containing the loaded Client, or empty if loading failed
     */
    @Override
    protected CompletableFuture<Optional<Client>> loadOnline(final UUID uuid, final String name) {
        sessions.merge(uuid, 1L, Long::sum);
        final Optional<Client> storedUser = this.getStoredExact(uuid);
        if (storedUser.isPresent() && storedUser.get().isLoaded()) {
            return CompletableFuture.completedFuture(storedUser);
        }

        // A copy kept from an earlier lookup may be older than what another server saved since, so it is read again
        return afterFlush(uuid).thenApplyAsync(ignored -> {
            Optional<Client> loaded = this.loads.byUuid(uuid);

            if (loaded.isEmpty()) {
                loaded = Optional.of(this.sqlLayer.create(uuid, name));
            }

            final Client fresh = loaded.get();
            final Client client = this.getStoredExact(uuid).map(held -> {
                held.copy(fresh);
                return held;
            }).orElse(fresh);
            this.storeNewClient(client, true).join();
            return Optional.of(client);
        }, executor).exceptionally(throwable -> {
            log.error("Failed to load online client " + uuid + " (" + name + ")", throwable).submit();
            return Optional.empty();
        });
    }

    /**
     * Loads an offline {@link Client} by first attempting to retrieve it from local storage and then,
     * if not found, attempting to retrieve it using a provided loader. The method applies timeouts to
     * both retrieval processes and logs any exceptions that occur.
     */
    protected Optional<Client> loadOffline(final Supplier<Optional<Client>> searchStorageFilter,
                                           final Supplier<Optional<Client>> loader) {

        try {
            // First check if client is already in the store
            Optional<Client> storedClient = searchStorageFilter.get();

            if (storedClient.isPresent()) {
                return storedClient;
            }

            // If not in store, try loading from database
            Optional<Client> loadedClient = loader.get();

            if (loadedClient.isPresent()) {
                this.storeNewClient(loadedClient.get(), false);
                return loadedClient;
            }

            return Optional.empty();
        } catch (Exception e) {
            log.error("Error in loadOffline", e).submit();
            return Optional.empty();
        }
    }

    /**
     *
     */
    @Override
    protected Optional<Client> loadOffline(@Nullable String name) {
        return this.loadOffline(() -> getStoredUser(client -> client.getName().equalsIgnoreCase(name)),
                () -> this.loads.byName(name)
        );
    }

    /**
     * Loads an offline {@link Client} based on the specified UUID by searching in the storage
     * and then SQL. This method applies timeouts for data retrieval
     * to ensure responsiveness.
     *
     * @param uuid the unique identifier of the
     */
    @Override
    protected Optional<Client> loadOffline(@Nullable UUID uuid) {
        return this.loadOffline(() -> getStoredExact(uuid),
                () -> this.loads.byUuid(uuid)
        );
    }

    /**
     * Retrieves a stored {@link Client} from the cache.
     */
    @Override
    public Optional<Client> getStoredExact(@Nullable UUID uuid) {
        if (uuid == null) {
            return Optional.empty();
        }

        return Optional.ofNullable(this.store.getIfPresent(uuid));
    }

    /**
     * Retrieves a stored {@link Client} from the cache that matches the given predicate.
     * If a matching {@link Client} is found, it is loaded into the storage.
     *
     * @param predicate the condition to match the {@link Client} instances against
     * @return an
     */
    @Override
    protected Optional<Client> getStoredUser(final Predicate<Client> predicate) {
        final Optional<Client> found = this.store.asMap().values().stream().filter(predicate).findFirst();
        found.ifPresent(this::load);
        return found;
    }

    /**
     * Retrieves an immutable set of all currently loaded Client objects.
     *
     * @return a Set containing all loaded Client instances present in the store.
     */
    @Override
    public Set<Client> getLoaded() {
        return Set.copyOf(this.store.asMap().values());
    }

    /**
     * Retrieves a set of currently online clients. A client is considered online
     * if their {@code isLoaded} method returns {@code true}, which indicates that
     * the underlying player is actively online in the system.
     *
     * @return an unmodifiable set containing all online Client instances present in the store.
     */
    @Override
    public Set<Client> getOnline() {
        return this.store.asMap().values().stream().filter(Client::isLoaded).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Processes statistical updates for both gamer and client data. The updates can be handled
     * either synchronously or asynchronously based on the provided parameter.
     *
     * @param async if true, the updates will be processed asynchronously; otherwise, they will
     *              be processed synchronously.
     */
    @Override
    public CompletableFuture<Void> processPropertyUpdates(boolean async) {
        return this.writes.flushAll(async);
    }

    public CompletableFuture<Void> processStatUpdates(Realm realm) {
        return this.writes.flushStats(getLoaded(), realm);
    }


    /**
     * Saves a property for the given client with the specified value.
     * This method utilizes the SQL layer to persist the property without
     * executing any asynchronous tasks or direct SQL queries within itself.
     *
     * @param client the client for whom the property is being saved
     * @
     */
    @Override
    public void saveProperty(Client client, String property, Object value) {
        // Does not need to be async as it doesnt actually execute any SQL queries
        this.writes.saveProperty(client, property, value, ceiling(client.getUniqueId()));
        announceIfElsewhere(client.getUniqueId());
    }

    /**
     * Saves a property associated with a gamer. This method doesn't
     */
    public void saveGamerProperty(Gamer gamer, String property, Object value) {
        // Does not need to be async as it doesnt actually execute any SQL queries
        this.writes.saveGamerProperty(gamer, property, value, ceiling(UUID.fromString(gamer.getUuid())));
    }

    /**
     * A player who is not on this server is held by another one, which only sees the change once it is written, so
     * it is written now rather than with the next batch.
     */
    private void announceIfElsewhere(UUID player) {
        if (Bukkit.getPlayer(player) == null) {
            flush(player).thenRun(() -> changes.announce(player, PlayerChange.PROPERTIES));
        }
    }

    /**
     * Saves the provided client instance to SQL.
     */
    @Override
    public void save(Client client) {
        this.sqlLayer.save(client).thenRun(() -> changes.announce(client.getUniqueId(), PlayerChange.RANK));
    }

    @Override
    public @NotNull CompletableFuture<Void> flush(@NotNull UUID player) {
        return writeChain.then(player, () -> writeQueued(player));
    }

    /**
     * Reads the client again now that this server owns them, since the copy loaded before the claim may be older than
     * what the last owner wrote before it released them.
     */
    @Override
    public @NotNull CompletableFuture<Void> arrived(@NotNull UUID player, long epoch) {
        final long ceiling = SessionProtocol.firstVersion(epoch + 1);
        ceilings.put(player, ceiling);
        releasedCeilings.invalidate(player);
        return afterFlush(player).thenAcceptAsync(ignored -> this.loads.byUuid(player)
                .ifPresent(fresh -> getStoredExact(player).ifPresent(held -> refresh(held, fresh, ceiling))), executor);
    }

    @Override
    public void released(@NotNull UUID player, long epoch) {
        final long ceiling = SessionProtocol.firstVersion(epoch + 1);
        // A newer lease on this same server keeps its own ceiling
        if (ceilings.remove(player, ceiling)) {
            releasedCeilings.put(player, ceiling);
        }
    }

    private @Nullable Long ceiling(@NotNull UUID player) {
        final Long held = ceilings.get(player);
        return held != null ? held : releasedCeilings.getIfPresent(player);
    }

    /**
     * Replaces what is held with what is stored, except the properties this server changed and has yet to write. Those
     * are newer, such as the defaults a first login sets before the claim or what changed while the player was handed
     * over, so they are kept and written again under the new lease, since the old lease's writes now lose to its fence.
     */
    private void refresh(@NotNull Client held, @NotNull Client fresh, long ceiling) {
        final UUID id = held.getUniqueId();
        final Gamer gamer = held.getGamer();
        final Map<String, Object> clientPending = unwritten(held.getProperties().getMap(), writes.pendingClientProperties(id));
        final Map<String, Object> gamerPending = unwritten(gamer.getProperties().getMap(), writes.pendingGamerProperties(id));
        final boolean newClient = held.isNewClient();

        held.copy(fresh);
        held.setNewClient(newClient || fresh.isNewClient());
        clientPending.forEach((key, value) -> {
            held.getProperties().getMap().put(key, value);
            writes.saveProperty(held, key, value, ceiling);
        });
        gamerPending.forEach((key, value) -> {
            gamer.getProperties().getMap().put(key, value);
            writes.saveGamerProperty(gamer, key, value, ceiling);
        });
    }

    private static Map<String, Object> unwritten(Map<String, Object> held, Set<String> pending) {
        final Map<String, Object> values = new HashMap<>();
        pending.forEach(key -> {
            final Object value = held.get(key);
            if (value != null) {
                values.put(key, value);
            }
        });
        return values;
    }

    /** Completes once every write of the player's queued changes already started has landed. */
    public @NotNull CompletableFuture<Void> afterFlush(@NotNull UUID player) {
        return writeChain.settled(player);
    }

    private CompletableFuture<Void> writeQueued(UUID player) {
        final CompletableFuture<Void> properties = this.writes.flush(player, true);
        final CompletableFuture<Void> stats = getStoredExact(player)
                .map(client -> this.writes.flushStats(Set.of(client), Core.getCurrentRealm()))
                .orElseGet(() -> CompletableFuture.completedFuture(null));
        return CompletableFuture.allOf(properties, stats);
    }

    /**
     * Saves the target client to the ignore list of the specified client.
     * The ignore relationship is persisted in the SQL database.
     *
     * @param client the client performing the ignore operation
     * @param target the client to be ignored
     */
    public void saveIgnore(Client client, Client target) {
        client.getIgnores().add(target.getUniqueId());
        this.sqlLayer.saveIgnore(client, target);
    }

    /**
     * Removes a target client from the ignore list of the specified client.
     * This operation updates both local and persistent storage layers,
     * including the SQL database.
     *
     * @param client The client whose ignore list will be modified.
     * @
     */
    public void removeIgnore(Client client, Client target) {
        client.getIgnores().remove(target.getUniqueId());
        this.sqlLayer.removeIgnore(client, target);
    }

    /**
     * Retrieves a list of players currently not engaged in combat. The method filters the online clients
     * based on their combat status and returns the corresponding player instances.
     *
     * @return a list of players who are currently out of combat
     */
    public List<Player> getPlayersOutOfCombat() {
        return getOnline().stream()
                .filter(client -> !client.getGamer().isInCombat())
                .map(client -> client.getGamer().getPlayer())
                .toList();
    }

    /**
     *
     */
    public List<Player> getPlayersInCombat() {
        return getOnline().stream()
                .filter(client -> client.getGamer().isInCombat())
                .map(client -> client.getGamer().getPlayer())
                .toList();
    }

    /**
     *
     */
    public boolean isInCombat(Player player) {
        return search().online(player).getGamer().isInCombat();
    }

    /**
     *
     */
    public boolean isMoving(Player player) {
        return search().online(player).getGamer().isMoving();
    }

    /**
     * Shortcut to increment the stat for a player
     *
     * @param player the player
     * @param amount the amount to increment by
     */
    public void incrementStat(Player player, IStat iStat, double amount) {
        search().online(player).getStatContainer().incrementStat(iStat, amount);
    }

    /**
     * Shortcut to increment the stat for a player
     *
     * @param player the player
     * @param amount the amount to increment by
     */
    public void incrementStat(Player player, IStat iStat, long amount) {
        search().online(player).getStatContainer().incrementStat(iStat, amount);
    }

    /**
     * Shortcut to increment the stat for an offline player. Will load the client if not already loaded, but will not make them online.
     *
     * @param id     the uuid of the player
     * @param iStat  the stat to increment
     * @param amount the amount to increment by
     */
    public void incrementStatOffline(UUID id, IStat iStat, long amount) {
        search().offline(id).thenAccept(clientOptional -> {
            UtilServer.runTask(BPvPPlugin.getPlugin(Core.class), () -> {
                clientOptional.ifPresent(client -> {
                    client.getStatContainer().incrementStat(iStat, amount);
                    // The server holding the player only sees the addition once it is written
                    if (Bukkit.getPlayer(id) == null) {
                        flush(id).thenRun(() -> changes.announce(id, PlayerChange.STATS));
                    }
                });
            });
        });
    }

    /**
     * Shortcut to increment the stat for an offline player. Will load the client if not already loaded, but will not make them online.
     *
     * @param id     the uuid of the player
     * @param iStat  the stat to increment
     * @param amount the amount to increment by
     */
    public void incrementStatOffline(UUID id, IStat iStat, double amount) {
        incrementStatOffline(id, iStat, IStat.getLongValueOfDouble(amount));
    }


}