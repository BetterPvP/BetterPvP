package me.mykindos.betterpvp.proxy.buildserver;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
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

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Gives builders with the build mod a button in the escape menu that does what {@code /server build} does, and answers
 * the mod's Leave button. A mod that is too old gets a button to download a new one instead. Everything else the mod says on the build server goes on to that server.
 */
public class BuildModListener {

    public static final ChannelIdentifier CHANNEL = MinecraftChannelIdentifier.from(BuildModCodec.CHANNEL);

    /** Each press asks Placement for a server, and a changed mod could send any number of them. */
    private static final Duration BETWEEN_PRESSES = Duration.ofSeconds(1);

    /** The jar the Build mod workflow made of the newest version. */
    private static final String DOWNLOAD = "https://github.com/BetterPvP/BetterPvP/releases/download/build-mod/betterpvp-build.jar";

    private final BuildTrips trips;
    private final LongSupplier clock;
    private final Map<UUID, Long> lastPress = new ConcurrentHashMap<>();

    public BuildModListener(BuildTrips trips) {
        this(trips, System::nanoTime);
    }

    BuildModListener(BuildTrips trips, LongSupplier clock) {
        this.trips = trips;
        this.clock = clock;
    }

    @Subscribe
    public void onMessage(PluginMessageEvent event) {
        if (!event.getIdentifier().equals(CHANNEL) || !(event.getSource() instanceof Player player)) {
            return;
        }
        final Optional<Object> message = BuildModCodec.decode(event.getData());
        final boolean building = trips.isBuilding(player);
        final boolean tooOld = message.orElse(null) instanceof Hello hello && hello.isTooOld();
        if (building && !tooOld && !message.equals(Optional.of(new Press(Press.LEAVE)))) {
            return;
        }

        event.setResult(PluginMessageEvent.ForwardResult.handled());
        if (message.orElse(null) instanceof Press && !mayPress(player)) {
            return;
        }
        if (tooOld) {
            if (player.hasPermission(BuildAccess.JOIN)) {
                show(player, new Buttons.Button("update", "minecraft:hopper", text(player, "proxy.build.update"), DOWNLOAD));
            }
        } else if (building) {
            trips.leave(player);
        } else if (message.isPresent() && player.hasPermission(BuildAccess.JOIN)) {
            answer(player, message.get());
        }
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        lastPress.remove(event.getPlayer().getUniqueId());
    }

    private boolean mayPress(Player player) {
        final long now = clock.getAsLong();
        final Long last = lastPress.get(player.getUniqueId());
        if (last != null && now - last < BETWEEN_PRESSES.toNanos()) {
            return false;
        }
        lastPress.put(player.getUniqueId(), now);
        return true;
    }

    private void answer(Player player, Object message) {
        if (message instanceof Hello) {
            show(player, new Buttons.Button(Press.BUILD_SERVER, "minecraft:brush", text(player, "proxy.build.button")));
        } else if (message.equals(new Press(Press.BUILD_SERVER))) {
            trips.go(player);
        }
    }

    private static void show(Player player, Buttons.Button button) {
        player.sendPluginMessage(CHANNEL, BuildModCodec.encode(new Buttons(List.of(button))));
    }

    private static String text(Player player, String key) {
        final Locale locale = Optional.ofNullable(player.getEffectiveLocale()).orElse(Locale.ENGLISH);
        return PlainTextComponentSerializer.plainText().serialize(GlobalTranslator.render(Component.translatable(key), locale));
    }
}
