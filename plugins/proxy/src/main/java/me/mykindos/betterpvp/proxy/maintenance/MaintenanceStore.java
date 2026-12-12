package me.mykindos.betterpvp.proxy.maintenance;

import java.io.IOException;

/**
 * Where the network keeps its maintenance flag and lists, shared by every proxy. A store reports every change,
 * including its own, to the {@link MaintenanceState} it was opened with.
 */
public interface MaintenanceStore extends AutoCloseable {

    void setEnabled(boolean enabled) throws IOException;

    /** Names are compared without case. */
    void add(MaintenanceList list, String name) throws IOException;

    void remove(MaintenanceList list, String name) throws IOException;

    @Override
    void close();
}
