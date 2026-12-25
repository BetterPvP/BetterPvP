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
        Minecraft.getInstance().smartCull = !on;
    }

    /** Someone who stops flying would fall out of the world. */
    static void tick(Minecraft client) {
        if (on && !client.player.getAbilities().flying) {
            client.player.getAbilities().flying = true;
            client.player.onUpdateAbilities();
        }
    }
}
