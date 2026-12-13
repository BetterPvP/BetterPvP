package me.mykindos.betterpvp.shops.npc;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.throwables.events.ThrowableHitEntityEvent;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.npc.NPC;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;

import java.util.UUID;

@Singleton
public class ShopsNPCListener implements Listener {

    private final SceneObjectRegistry npcRegistry;

    @Inject
    ShopsNPCListener(SceneObjectRegistry npcRegistry) {
        this.npcRegistry = npcRegistry;
    }

    private boolean isShopsNPC(UUID uuid) {
        return this.npcRegistry.getObject(uuid) instanceof NPC npc && npc.getFactory() instanceof ShopkeeperNPCFactory;
    }

    private boolean isShopsNPC(Entity entity) {
        return this.npcRegistry.getObject(entity.getUniqueId()) instanceof NPC npc && npc.getFactory() instanceof ShopkeeperNPCFactory;
    }

    @EventHandler
    public void onDamage(DamageEvent event) {
        if (isShopsNPC(event.getDamagee())) {
            event.cancel("shops.listener.npc.cannot-damage");
        }
    }

    @EventHandler
    public void onCollide(ThrowableHitEntityEvent event) {
        if (isShopsNPC(event.getCollision())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onCatch(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_ENTITY) {
            if (event.getCaught() == null) return;
            if (isShopsNPC(event.getCaught())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onFetchEntity(FetchNearbyEntityEvent<?> event) {
        event.getEntities().removeIf(entity -> {
            return isShopsNPC(entity.getKey());
        });
    }

}
