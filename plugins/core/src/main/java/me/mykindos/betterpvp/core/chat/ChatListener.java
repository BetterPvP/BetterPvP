package me.mykindos.betterpvp.core.chat;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import io.papermc.paper.event.player.AsyncChatEvent;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.channels.ServerChannelAudience;
import me.mykindos.betterpvp.core.chat.channels.ServerChatChannel;
import me.mykindos.betterpvp.core.chat.channels.events.PlayerChangeChatChannelEvent;
import me.mykindos.betterpvp.core.chat.network.NetworkChat;
import me.mykindos.betterpvp.core.chat.events.ChatReceivedEvent;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.chat.ignore.IIgnoreService;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.discord.DiscordMessage;
import me.mykindos.betterpvp.core.discord.DiscordWebhook;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;

import java.util.Collection;
import java.util.Set;

@CustomLog
@Singleton
public class ChatListener implements Listener {

    private final TypedConfig<DiscordConfig> discordConfig;

    private final Core core;
    private final ClientManager clientManager;
    private final IFilterService filterService;
    private final IIgnoreService ignoreService;
    private final NetworkChat networkChat;
    private final ServerChannelAudience serverChannelAudience;

    @Inject
    ChatListener(Core core, ClientManager clientManager, IFilterService filterService,
                 IIgnoreService ignoreService, NetworkChat networkChat, TypedConfig<DiscordConfig> discordConfig,
                 ServerChannelAudience serverChannelAudience) {
        this.discordConfig = discordConfig;
        this.core = core;
        this.clientManager = clientManager;
        this.filterService = filterService;
        this.ignoreService = ignoreService;
        this.networkChat = networkChat;
        this.serverChannelAudience = serverChannelAudience;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAsyncChat(AsyncChatEvent event) {

        event.setCancelled(true);

        Player player = event.getPlayer();
        Client client = clientManager.search().online(player);

        Component message = event.message().color(NamedTextColor.WHITE);
        message = message.decorations(Set.of(TextDecoration.values()), false);

        ChatSentEvent chatSent = new ChatSentEvent(player, client.getGamer().getChatChannel(), Component.text(UtilFormat.spoofNameForLunar(player.getName()) + ": "), message);
        Bukkit.getPluginManager().callEvent(chatSent);
        if (chatSent.isCancelled()) {
            log.info("ChatSentEvent cancelled for {} - {}", chatSent.getPlayer().getName(), chatSent.getCancelReason()).submit();
        }

        logChatToDiscord(event.getPlayer(), message);

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFinishSendingChat(ChatSentEvent event) {
        if (event.isCancelled()) return;

        Player player = event.getPlayer();
        Client client = clientManager.search().online(event.getPlayer());

        filterService.filterMessage(event.getMessage()).thenAccept(filteredMessage -> {
            networkChat.relay(player, event.getChannel(), event.getPrefix(), filteredMessage);

            // Only the plain server channel is heard by whoever is around. Others that read as SERVER, like the
            // shadow filter's, keep a roster of their own.
            final Collection<? extends Player> audience = event.getChannel() instanceof ServerChatChannel
                    ? serverChannelAudience.around(player)
                    : event.getChannel().getAudience(player);
            for (Player onlinePlayer : audience) {
                // If a per-recipient renderer is provided (e.g. /showitem localizing its hover item into the
                // recipient's locale), use it for this recipient; otherwise deliver the shared filtered message.
                final Component recipientMessage = event.getMessageRenderer() != null
                        ? event.getMessageRenderer().apply(onlinePlayer)
                        : filteredMessage;
                ChatReceivedEvent chatReceived = UtilServer.callEvent(new ChatReceivedEvent(player, client, onlinePlayer, event.getChannel().getChannel(), event.getPrefix(), recipientMessage));
                if (chatReceived.isCancelled()) {
                    log.info("ChatReceivedEvent cancelled for {} - {}", onlinePlayer.getName(), event.getCancelReason()).submit();
                }
            }
        }).exceptionally(throwable -> {
            log.error("Error filtering message", throwable).submit();
            return null;
        });

    }

    @EventHandler(ignoreCancelled = true)
    public void onChatFromIgnore(ChatReceivedEvent event) {
        final Client sender = event.getClient();
        final Client receiver = clientManager.search().online(event.getTarget());
        if (ignoreService.isClientIgnored(receiver, sender)) {
            event.setCancelled(true);
            event.setCancelReason(receiver.getName() + " ignores " + sender.getName());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChatDisabled(ChatReceivedEvent event) {
        if (event.isCancelled()) return;
        if (event.getChannel() != ChatChannel.SERVER) return;
        Client client = clientManager.search().online(event.getTarget());
        if (!((boolean) client.getProperty(ClientProperty.CHAT_ENABLED).orElse(false))) {
            if (!event.getClient().hasRank(Rank.TRIAL_MOD)) {
                event.setCancelled(true);
                event.setCancelReason("Player has chat disabled");
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChatReceived(ChatReceivedEvent event) {
        if (event.isCancelled()) return;



        if (event.getChannel() == ChatChannel.SERVER) {
            event.setPrefix(event.getPrefix().color(NamedTextColor.YELLOW));
            Component rankPrefix = event.getClient().getTag(true);
            String mediaChannel = (String) event.getClient().getProperty(ClientProperty.MEDIA_CHANNEL).orElse("");
            if (!mediaChannel.isEmpty()) {
                rankPrefix = rankPrefix.clickEvent(ClickEvent.openUrl(mediaChannel));
            }
            event.setPrefix(rankPrefix.append(event.getPrefix().decoration(TextDecoration.BOLD, false)));
        }

        Component finalMessage = event.getPrefix().append(event.getMessage());
        if (event.getServer() != null) {
            finalMessage = Component.text(event.getServer() + " ", NamedTextColor.WHITE).append(finalMessage);
        }
        event.getTarget().sendMessage(finalMessage);

    }

    @EventHandler
    public void onChangeChatChannel(PlayerChangeChatChannelEvent event) {
        if (event.isCancelled()) return;
        if (event.getTargetChannel() == ChatChannel.SERVER) {
            event.setNewChannel(ServerChatChannel.getInstance());
        }

    }

    @EventHandler
    public void onSignEdit(final SignChangeEvent event) {
        // Since a sign is essentially one message, we want to filter all its lines together.
        final StringBuilder messageBuilder = new StringBuilder();
        for (final Component line : event.lines()) {
            // Since Signs can have component lines, we have to serialize each line into plain text to filter it.
            messageBuilder.append(' ').append(PlainTextComponentSerializer.plainText().serialize(line));
        }
        // Since the SignChangeEvent is fired on the main thread, we have to check the filter asynchronously.
        filterService.isFiltered(messageBuilder.toString()).thenAccept(filtered -> {
            if (Boolean.TRUE.equals(filtered)) {
                // If the line wasn't filtered, we don't need to do anything
                UtilServer.runTask(core, () -> {
                    // Update the sign to clear its lines
                    if (event.getBlock().getState() instanceof Sign sign) {
                        SignSide side = sign.getSide(event.getSide());
                        final Component cleared = Component.text("");
                        // Minecraft signs have only 4 lines
                        for (int i = 0; i < 4; i++) {
                            side.line(i, cleared);
                        }
                        // We want to update the sign without triggering a game physics update
                        sign.update(false, false);
                    }
                });
            }
        }).exceptionally(throwable -> {
            log.error("Error filtering sign message", throwable).submit();
            return null;
        });
    }

    private void logChatToDiscord(Player player, Component message) {
        final DiscordConfig settings = discordConfig.get();
        if (!settings.getChatWebhook().isEmpty()) {
            DiscordWebhook webhook = new DiscordWebhook(settings.getChatWebhook());
            webhook.send(DiscordMessage.builder()
                    .username(player.getName())
                    .messageContent(PlainTextComponentSerializer.plainText().serialize(message))
                    .build());
        }
    }


}
