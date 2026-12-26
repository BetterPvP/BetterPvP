package me.mykindos.betterpvp.core.supplycrate;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.AccessLevel;
import lombok.Getter;
import me.mykindos.betterpvp.core.models.Models;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

@Singleton
@Getter
public class SupplyCrateController {

    private final Set<SupplyCrate> supplyCrates = new HashSet<>();

    @Getter(AccessLevel.NONE)
    private final Models models;

    @Inject
    SupplyCrateController(Models models) {
        this.models = models;
    }

    public SupplyCrate spawnSupplyCrate(SupplyCrateType type, Location location, @Nullable Player caller) {
        final SupplyCrate projectile = new SupplyCrate(models, caller, location, type, 1 * 60 * 1000L);
        projectile.redirect(new Vector(0, -projectile.getType().getFallSpeed(), 0));
        supplyCrates.add(projectile);
        return projectile;
    }

}
