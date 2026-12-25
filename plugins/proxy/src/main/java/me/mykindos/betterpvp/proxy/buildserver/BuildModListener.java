package me.mykindos.betterpvp.proxy.buildserver;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.messages.ChannelIdentifier;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Gives builders with the build mod a button in the escape menu that does what {@code /server build} does, and answers
 * the mod's Leave button. Everything else the mod says on the build server goes on to that server.
 */
public class BuildModListener {

    public static final ChannelIdentifier CHANNEL = MinecraftChannelIdentifier.from(BuildModCodec.CHANNEL);

    private final BuildTrips trips;

    public BuildModListener(BuildTrips trips) {
        this.trips = trips;
    }

    @Subscribe
    public void onMessage(PluginMessageEvent event) {
        if (!event.getIdentifier().equals(CHANNEL) || !(event.getSource() instanceof Player player)) {
            return;
        }
        final Optional<Object> message = BuildModCodec.decode(event.getData());
        final boolean building = trips.isBuilding(player);
        if (building && !message.equals(Optional.of(new Press(Press.LEAVE)))) {
            return;
        }

        event.setResult(PluginMessageEvent.ForwardResult.handled());
        if (building) {
            trips.leave(player);
        } else if (message.isPresent() && player.hasPermission(BuildAccess.JOIN)) {
            answer(player, message.get());
        }
    }

    private void answer(Player player, Object message) {
        if (message instanceof Hello) {
            final Locale locale = Optional.ofNullable(player.getEffectiveLocale()).orElse(Locale.ENGLISH);
            final String label = PlainTextComponentSerializer.plainText().serialize(
                    GlobalTranslator.render(Component.translatable("proxy.build.button"), locale));
            player.sendPluginMessage(CHANNEL, BuildModCodec.encode(new Buttons(List.of(
                    new Buttons.Button(Press.BUILD_SERVER, "minecraft:brush", label)))));
        } else if (message.equals(new Press(Press.BUILD_SERVER))) {
            trips.go(player);
        }
    }
}
