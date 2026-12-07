package me.mykindos.betterpvp.core.logging.item;

import lombok.Value;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.HashMap;

/**
 * One step of a unique item's trail, as /search shows it: the item action, when it happened, and the context keys
 * the item formatters read, such as the item, the players and the place.
 */
@Value
public class ItemTrailStep {

    String action;
    long timestamp;
    HashMap<String, String> context;

    public Component getRelativeTimeComponent() {
        return Translations.component("core.log.cached-log.1",
                Component.text(UtilTime.getTime((System.currentTimeMillis() - timestamp), 2), NamedTextColor.WHITE))
                .append(Component.text(" "));
    }

    public Component getAbsoluteTimeComponent() {
        return Component.text(UtilTime.getDateTime(timestamp), NamedTextColor.WHITE);
    }

}
