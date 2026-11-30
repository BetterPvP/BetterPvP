package me.mykindos.betterpvp.clans.progression;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.progression.Progression;
import org.bukkit.Bukkit;

import java.util.Objects;

/**
 * The Progression plugin, for the Clans listeners that reach into it. Only built when Progression is installed.
 */
@Singleton
public class ProgressionAdapter {

    @Getter
    private final Progression progression;

    @Inject
    ProgressionAdapter() {
        this.progression = Objects.requireNonNull((Progression) Bukkit.getPluginManager().getPlugin("Progression"));
    }

}
