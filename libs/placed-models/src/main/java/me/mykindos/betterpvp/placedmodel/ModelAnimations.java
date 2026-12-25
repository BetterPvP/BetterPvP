package me.mykindos.betterpvp.placedmodel;

import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;

/**
 * Which animations each model has. Only the plugin that draws models can read them, so it leaves them on the default world for
 * every other plugin.
 */
@UtilityClass
public class ModelAnimations {

    private static final String KEY = "betterpvp:model_animations";

    public static void set(Plugin plugin, Map<String, List<String>> byModel) {
        Bukkit.getWorlds().getFirst().setMetadata(KEY, new FixedMetadataValue(plugin, Map.copyOf(byModel)));
    }

    /** Empty as well when nothing on this server draws the model. */
    public static List<String> of(String model) {
        return Bukkit.getWorlds().getFirst().getMetadata(KEY).stream().findFirst()
                .map(value -> ((Map<String, List<String>>) value.value()).get(model)).orElse(List.of());
    }
}
