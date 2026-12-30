package me.mykindos.betterpvp.core.client.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.events.ClientFetchExternalDataEvent;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.events.ClientQuitEvent;
import me.mykindos.betterpvp.core.client.events.ClientUnloadEvent;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.properties.ClientPropertyUpdateEvent;
import me.mykindos.betterpvp.core.combat.attack.MeleeCombatSettings;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarMode;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@CustomLog
@Singleton
public class ClientListener implements Listener {

    private static final String LOADING_CLIENT_FORMAT = "Loading client... {}";
    private static final String SERVER_STILL_LOADING_ERROR = "The server is still starting!";

    private final Core core;
    private final ClientManager clientManager;
    private final MeleeCombatSettings meleeCombatSettings;
    private final TypedConfig<ClientConfig> clientConfig;

    private boolean serverLoaded;
    private final Set<UUID> usersLoading = Collections.synchronizedSet(new HashSet<>());

    @Inject
    ClientListener(Core core, ClientManager clientManager, MeleeCombatSettings meleeCombatSettings,
                   TypedConfig<ClientConfig> clientConfig) {
        this.core = core;
        this.clientManager = clientManager;
        this.meleeCombatSettings = meleeCombatSettings;
        this.clientConfig = clientConfig;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerLoad(final ServerLoadEvent event) {
        // Loading all clients that are in the server while loading
        Bukkit.getOnlinePlayers().forEach(player -> clientManager.loadOnline(player.getUniqueId(), player.getName()).thenApply(clientOptional -> {
            clientOptional.ifPresent(client -> {
                client.setOnline(true);
                Bukkit.getPluginManager().callEvent(new ClientJoinEvent(client, player));
            });
            return null;
        }));

        this.serverLoaded = true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(final PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        final Client client = clientManager.search().online(player);
        client.setOnline(true);
        checkUnsetProperties(client);

        final ClientJoinEvent joinEvent = new ClientJoinEvent(client, player);
        Bukkit.getPluginManager().callEvent(joinEvent); // Call event after client is loaded
        event.joinMessage(joinEvent.getJoinMessage());

        if (client.hasRank(Rank.ADMIN)) {
            player.setOp(true);
        }

        if (!player.getName().equalsIgnoreCase(client.getName())) {
            clientManager.getSqlLayer().updateClientName(client, player.getName());
            client.setName(player.getName());
        }
    }

    // Before the session handoff, which releases the player once their queued changes are written
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLeave(final PlayerQuitEvent event) {
        final Player player = event.getPlayer();
        final Optional<Client> clientOpt = clientManager.getStoredExact(player.getUniqueId());
        clientOpt.ifPresent(client -> {
            final ClientQuitEvent quitEvent = UtilServer.callEvent(new ClientQuitEvent(client, player));
            event.quitMessage(quitEvent.getQuitMessage());
            client.setOnline(false);

            // A write that failed stays queued for the next batch, so the cached copy goes either way. The player still
            // counts as online during this event, and an online player's client is never unloaded, so it goes afterwards
            final long session = clientManager.session(client.getUniqueId());
            clientManager.flush(client.getUniqueId()).whenComplete((ignored, failure) ->
                    UtilServer.runTask(core, () -> clientManager.unload(client, session)));

        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLoad(final AsyncPlayerPreLoginEvent event) throws InterruptedException {
        if (!this.serverLoaded) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Component.text(SERVER_STILL_LOADING_ERROR));
            return;
        }

        this.usersLoading.add(event.getUniqueId());

        try {
            log.info(LOADING_CLIENT_FORMAT, event.getName()).submit();
            Optional<Client> client = this.clientManager.loadOnline(
                    event.getUniqueId(),
                    event.getName()
            ).join();

            if (client.isEmpty()) {
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Component.text(ClientManager.LOAD_ERROR_FORMAT_ENTITY));
                return;
            }
        } finally {
            // Always remove from usersLoading, whether successful or not
            this.usersLoading.remove(event.getUniqueId());
        }

    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlayerJoin(PlayerJoinEvent event) {
        final Client client = clientManager.search().online(event.getPlayer());
        event.getPlayer().setMetadata("clientId", new FixedMetadataValue(core, client.getId()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerPreLogin(AsyncPlayerPreLoginEvent event) {

        Optional<Client> clientOptional = clientManager.search().online(event.getUniqueId());
        if (clientOptional.isEmpty()) {
            if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) {
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Component.text(ClientManager.LOAD_ERROR_FORMAT_ENTITY));
            }
            return;
        }

        final Client client = clientOptional.get();
        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.KICK_FULL || event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST) {


            if (client.hasRank(Rank.TRIAL_MOD)) {
                event.allow();
                return;
            }
        }

        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.KICK_BANNED) {
            if (client.hasRank(Rank.DEVELOPER)) {
                event.allow();
            }
            return;
        }

        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            if (Bukkit.getOnlinePlayers().size() >= clientConfig.get().getMaxPlayers() && !client.hasRank(Rank.TRIAL_MOD)) {
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_FULL, Component.text("The server is full!"));
                return;
            }
        }

        final String pepper = clientConfig.get().getPepper();
        if(pepper != null && !pepper.isEmpty()) {
            String hostAddress = event.getAddress().getHostAddress();
            String hashedAddress = UtilFormat.hashWithSalt(hostAddress, pepper);

            clientManager.getSqlLayer().saveClientAddress(client, hashedAddress);
        }
        log.info("{} ({}) logged in", event.getName(), event.getUniqueId()).submit();

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClientLogin(ClientJoinEvent event) {
        AttributeInstance attribute = event.getPlayer().getAttribute(Attribute.ATTACK_SPEED);
        if (attribute != null) {
            // With the cooldown model off this is set absurdly high, which force removes the attack indicator
            // and pins every swing at full strength. With it on it is the server's melee cadence, so the
            // indicator fills exactly as the melee damage delay expires.
            final double target = meleeCombatSettings.getPlayerBaseAttackSpeed();
            if (attribute.getBaseValue() != target) {
                attribute.setBaseValue(target);
                event.getPlayer().saveData();
            }
        }

        event.getClient().setConnectionTime(System.currentTimeMillis());
        log.info("{} ({}) joined", event.getPlayer().getName(), event.getPlayer().getUniqueId()).submit();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClientQuit(ClientQuitEvent event) {
        Client client = event.getClient();
        final long now = System.currentTimeMillis();
        final long played = now - client.getConnectionTime();
        final long clientPlayed = (long) client.getProperty(ClientProperty.TIME_PLAYED).orElse(0L) + played;
        final long gamerPlayed = (long) client.getGamer().getProperty(GamerProperty.TIME_PLAYED).orElse(0L) + played;

        // Queued here, not through the deferred update event, so the flush at quit writes them
        client.putProperty(ClientProperty.TIME_PLAYED.name(), clientPlayed, true);
        client.putProperty(ClientProperty.LAST_LOGIN.name(), now, true);
        client.getGamer().putProperty(GamerProperty.TIME_PLAYED.name(), gamerPlayed, true);
        clientManager.saveProperty(client, ClientProperty.TIME_PLAYED.name(), clientPlayed);
        clientManager.saveProperty(client, ClientProperty.LAST_LOGIN.name(), now);
        clientManager.saveGamerProperty(client.getGamer(), GamerProperty.TIME_PLAYED.name(), gamerPlayed);
        client.setConnectionTime(now);
        log.info("{} ({}) quit", event.getPlayer().getName(), event.getPlayer().getUniqueId()).submit();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSettingsUpdated(ClientPropertyUpdateEvent event) {
        if (event.isStored()) {
            return;
        }
        this.clientManager.saveProperty(event.getContainer(), event.getProperty(), event.getNewValue());
    }

    private void checkUnsetProperties(Client client) {

        ClientProperty chatEnabledProperty = ClientProperty.CHAT_ENABLED;
        Optional<Integer> chatEnabledOptional = client.getProperty(chatEnabledProperty);
        if (chatEnabledOptional.isEmpty()) {
            client.saveProperty(chatEnabledProperty, true);
        }

        Optional<Object> sidebarModeOptional = client.getProperty(ClientProperty.SIDEBAR_MODE);
        if (sidebarModeOptional.isEmpty()) {
            client.saveProperty(ClientProperty.SIDEBAR_MODE, SidebarMode.HUD.name());
        } else if (!(sidebarModeOptional.get() instanceof String)) {
            // Convert a cached legacy boolean value (true -> HUD, false -> DISABLED)
            client.saveProperty(ClientProperty.SIDEBAR_MODE, SidebarMode.parse(sidebarModeOptional.get()).name());
        }

        Optional<Boolean> tipsOptional = client.getProperty(ClientProperty.TIPS_ENABLED);
        if (tipsOptional.isEmpty()) {
            client.saveProperty(ClientProperty.TIPS_ENABLED, true);
        }

        Optional<Boolean> dropOptional = client.getProperty(ClientProperty.DROP_PROTECTION_ENABLED);
        if (dropOptional.isEmpty()) {
            client.saveProperty(ClientProperty.DROP_PROTECTION_ENABLED, true);
        }

        Optional<Boolean> mapPoiOptional = client.getProperty(ClientProperty.MAP_POINTS_OF_INTEREST);
        if (mapPoiOptional.isEmpty()) {
            client.saveProperty(ClientProperty.MAP_POINTS_OF_INTEREST, true);
        }

        Optional<Boolean> mapPlayerCaptionOptional = client.getProperty(ClientProperty.MAP_PLAYER_NAMES);
        if (mapPlayerCaptionOptional.isEmpty()) {
            client.saveProperty(ClientProperty.MAP_PLAYER_NAMES, false);
        }

        Optional<Boolean> cooldownSoundOptional = client.getProperty(ClientProperty.COOLDOWN_SOUNDS_ENABLED);
        if (cooldownSoundOptional.isEmpty()) {
            client.saveProperty(ClientProperty.COOLDOWN_SOUNDS_ENABLED, true);
        }

        Optional<Boolean> territoryPopupOptional = client.getProperty(ClientProperty.TERRITORY_POPUPS_ENABLED);
        if (territoryPopupOptional.isEmpty()) {
            client.saveProperty(ClientProperty.TERRITORY_POPUPS_ENABLED, true);
        }

        Optional<Boolean> dungeonInviteAlliesOptional = client.getProperty(ClientProperty.DUNGEON_INCLUDE_ALLIES);
        if (dungeonInviteAlliesOptional.isEmpty()) {
            client.saveProperty(ClientProperty.DUNGEON_INCLUDE_ALLIES, true);
        }

        Optional<String> mediaChannelOptional = client.getProperty(ClientProperty.MEDIA_CHANNEL);
        if (mediaChannelOptional.isEmpty()) {
            client.saveProperty(ClientProperty.MEDIA_CHANNEL, "");
        }

        Optional<String> showTagOptional = client.getProperty(ClientProperty.SHOW_TAG);
        if (showTagOptional.isEmpty()) {
            client.saveProperty(ClientProperty.SHOW_TAG, Rank.ShowTag.SHORT.name());
        }

        Optional<Long> lastLoginOptional = client.getProperty(ClientProperty.LAST_LOGIN);
        if (lastLoginOptional.isEmpty()) {
            client.saveProperty(ClientProperty.LAST_LOGIN, 0L);
        }

    }

    @UpdateEvent(delay = 120_000)
    public void processStatUpdates() {
        try {
            for (Player player : Bukkit.getOnlinePlayers()) {
                Client client = clientManager.search().online(player);

                ClientFetchExternalDataEvent clientFetchExternalDataEvent = UtilServer.callEvent(new ClientFetchExternalDataEvent(client));
                if (clientFetchExternalDataEvent.getData().isEmpty()) continue;

                clientFetchExternalDataEvent.getData().forEach(client::saveProperty);
            }

        } catch (Exception e) {
            log.error("Error fetching external data", e).submit();
        } finally {
            try {
                this.clientManager.processPropertyUpdates(true);
                this.clientManager.processStatUpdates(Core.getCurrentRealm());
            } catch (Exception ex) {
                log.error("Error processing stat updates", ex).submit();
                if (ex.getCause() != null) {
                    log.error("Cause: ", ex.getCause()).submit();
                }
            }
        }

    }

    @EventHandler
    public void onClientUnload(ClientUnloadEvent event) {
        log.info("{} ({}) was unloaded from the cache", event.getClient().getName(), event.getClient().getUuid()).submit();
    }

}
