package me.mykindos.betterpvp.core.effects.listeners.effects;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

@Singleton
public class NoJumpListener implements Listener {

    @Inject
    NoJumpListener() {
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {

        // Reset the player's jump strength on logout
        AttributeInstance noJumpAttribute = event.getPlayer().getAttribute(Attribute.JUMP_STRENGTH);
        if(noJumpAttribute != null) {
            noJumpAttribute.setBaseValue(noJumpAttribute.getDefaultValue());
        }
    }

}
