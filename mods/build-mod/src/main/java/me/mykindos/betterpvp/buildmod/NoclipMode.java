package me.mykindos.betterpvp.buildmod;

import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.client.Minecraft;

/** Whether the player flies through blocks. The server decides that. Static, since the game's own classes ask for it. */
@UtilityClass
public class NoclipMode {

    @Getter
    private boolean on;

    static void set(boolean on) {
        NoclipMode.on = on;
        // From inside a block the game would take everything behind it for hidden
        final Minecraft client = Minecraft.getInstance();
        client.smartCull = !on;
        if (on && client.player != null) {
            // On the ground the game always pulls down a little, which would sink them into it
            client.player.setDeltaMovement(client.player.getDeltaMovement().multiply(1, 0, 1));
            tick(client);
        }
    }

    /** Someone who stops flying would fall out of the world. */
    static void tick(Minecraft client) {
        if (on && !client.player.getAbilities().flying) {
            client.player.getAbilities().flying = true;
            client.player.onUpdateAbilities();
        }
    }
}
