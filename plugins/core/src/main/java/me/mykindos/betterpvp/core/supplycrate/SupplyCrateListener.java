package me.mykindos.betterpvp.core.supplycrate;

import dev.brauw.golem.api.ModelClickEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Sound;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Iterator;
import java.util.Optional;

@Singleton
public class SupplyCrateListener implements Listener {

    private final SupplyCrateController controller;
    private final Core core;

    @Inject
    SupplyCrateListener(SupplyCrateController supplyCrateController, Core core) {
        this.controller = supplyCrateController;
        this.core = core;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRightClick(ModelClickEvent event) {
        if (event.isHit()) {
            return;
        }

        final Optional<SupplyCrate> supplyCrateOptional = controller.getSupplyCrates().stream()
                .filter(stored -> stored.getModel().equals(event.getModel()))
                .findFirst();
        if (supplyCrateOptional.isEmpty()) {
            return; // Not a supply crate
        }

        final SupplyCrate supplyCrate = supplyCrateOptional.get();
        if (!supplyCrate.isImpacted() || supplyCrate.isMarkForRemoval()) {
            return; // Hasn't hit the ground or is being removed
        }

        if (!tryAwardLoot(supplyCrate)) {
            UtilServer.runTaskLater(core, () -> {
                if (supplyCrate.isMarkForRemoval()) {
                    return;
                }
                supplyCrate.setMarkForRemoval(true);
            }, 20L);
        }
    }

    @UpdateEvent
    public void onTick() {
        final Iterator<SupplyCrate> iterator = this.controller.getSupplyCrates().iterator();
        while (iterator.hasNext()) {
            SupplyCrate supplyCrate = iterator.next();

            // Forcefully removed
            if (supplyCrate.isMarkForRemoval()) {
                supplyCrate.remove();
                iterator.remove();
                continue;
            }

            // Needs to explode with remaining items
            if (supplyCrate.isExpired()) {
                supplyCrate.remove();
                iterator.remove();
                while (supplyCrate.hasLoot()) {
                    tryAwardLoot(supplyCrate);
                }
                continue;
            }

            supplyCrate.tick();
        }
    }

    private boolean tryAwardLoot(SupplyCrate supplyCrate) {
        if (!supplyCrate.hasLoot()) {
            return false;
        }

        supplyCrate.awardNextLoot();
        new SoundEffect(Sound.BLOCK_BEEHIVE_EXIT, 0.7f, 1f).play(supplyCrate.getLocation());
        return true;
    }

}
