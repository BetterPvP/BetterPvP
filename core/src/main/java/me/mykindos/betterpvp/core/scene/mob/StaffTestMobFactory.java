package me.mykindos.betterpvp.core.scene.mob;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import org.bukkit.Location;
import org.bukkit.entity.Vindicator;
import org.jetbrains.annotations.NotNull;

/** Spawns {@link StaffTestMob}s for {@code /testmob spawn}. */
@Singleton
public class StaffTestMobFactory extends SceneObjectFactory {

    private final DamageEventProcessor damageEventProcessor;

    @Inject
    StaffTestMobFactory(@NotNull SceneObjectRegistry registry, @NotNull DamageEventProcessor damageEventProcessor) {
        super("testmob", registry);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String[] getTypes() {
        return new String[0];
    }

    @Override
    public StaffTestMob spawnDefault(@NotNull Location location, @NotNull String type) {
        throw new UnsupportedOperationException("Test mobs are spawned with /testmob spawn");
    }

    /** Spawns a test mob standing at {@code location}, with its home there. */
    public StaffTestMob spawn(@NotNull Location location) {
        // Without randomized data the body never spawns with gear.
        final Vindicator body = location.getWorld().spawn(location, Vindicator.class, false, spawned -> {
            spawned.setPersistent(false);
            spawned.setRemoveWhenFarAway(false);
        });
        return spawn(new StaffTestMob(this, damageEventProcessor), body);
    }
}
