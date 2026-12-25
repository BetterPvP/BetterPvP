package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

/** Talks to the build mod of builders. A visitor's mod gets no answer, so it shows nothing. */
@Singleton
class ModMessages implements PluginMessageListener {

    private final BuildServerPlugin plugin;

    @Inject
    ModMessages(BuildServerPlugin plugin) {
        this.plugin = plugin;
    }

    void register() {
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, BuildModCodec.CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, BuildModCodec.CHANNEL, this);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] bytes) {
        if (Builders.isBuilder(player) && BuildModCodec.decode(bytes).orElse(null) instanceof Hello) {
            // The proxies answer this one
            send(player, new Buttons(List.of(new Buttons.Button(Press.LEAVE, "minecraft:oak_door",
                    text(player, "buildserver.button.leave")))));
        }
    }

    private void send(Player player, Object message) {
        player.sendPluginMessage(plugin, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
    }

    private static String text(Player player, String key) {
        return PlainTextComponentSerializer.plainText().serialize(
                GlobalTranslator.render(Component.translatable(key), player.locale()));
    }
}
