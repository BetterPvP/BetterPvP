package me.mykindos.betterpvp.core.world.settler;

import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

public enum SettlerKind {
    /** Builds: every construction job needs a number of these to start. */
    WORKER,
    /** Lives at the site and wanders around it. */
    RESIDENT;

    public @NotNull Component displayName() {
        return Translations.component("core.settler.kind." + name().toLowerCase(Locale.ROOT));
    }
}
