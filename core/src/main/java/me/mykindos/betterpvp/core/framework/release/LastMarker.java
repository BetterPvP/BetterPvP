package me.mykindos.betterpvp.core.framework.release;

import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.atomic.AtomicReference;

/** The marker a reader last acted on, so a repeated notice is ignored and a moved one is not. */
public class LastMarker {

    private final AtomicReference<String> last = new AtomicReference<>();

    /** Whether the notice carries a marker this reader has not acted on yet, which it then remembers. */
    public boolean moved(@NotNull BusMessage notice) {
        final String marker = notice.getOrDefault(ReleaseMessages.MARKER, "");
        return !marker.equals(last.getAndSet(marker));
    }
}
