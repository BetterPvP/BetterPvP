package me.mykindos.betterpvp.buildmod;

import java.util.List;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;

/** Says hello to every server and shows the buttons that one of ours answers with. */
public final class BuildMod implements ClientModInitializer {

    private static final int MARGIN = 8;
    private static final int GAP = 4;

    private List<Buttons.Button> buttons = List.of();

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.serverboundPlay().register(BuildPayload.TYPE, BuildPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BuildPayload.TYPE, BuildPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(BuildPayload.TYPE, (payload, context) ->
                payload.read().ifPresent(this::receive));
        // Moving between servers behind a proxy joins again without a disconnect
        ClientPlayConnectionEvents.JOIN.register((connection, sender, client) -> {
            buttons = List.of();
            ClientPlayNetworking.send(BuildPayload.of(new Hello(Hello.PROTOCOL)));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> client.execute(() -> buttons = List.of()));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof PauseScreen menu && menu.showsPauseMenu()) {
                addButtons(screen);
            }
        });
    }

    private void receive(Object message) {
        if (message instanceof Buttons shown) {
            buttons = shown.getButtons();
        }
    }

    private void addButtons(Screen screen) {
        int x = MARGIN;
        for (Buttons.Button button : buttons) {
            Screens.getWidgets(screen).add(new IconButton(x, screen.height - MARGIN - IconButton.SIZE,
                    button.getIcon(), button.getLabel(), () -> press(screen, button)));
            x += IconButton.SIZE + GAP;
        }
    }

    /** Back to the game, where the server's answer shows. */
    private static void press(Screen screen, Buttons.Button button) {
        screen.onClose();
        ClientPlayNetworking.send(BuildPayload.of(new Press(button.getAction())));
    }
}
