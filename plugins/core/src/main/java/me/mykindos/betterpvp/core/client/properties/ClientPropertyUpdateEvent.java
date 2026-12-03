package me.mykindos.betterpvp.core.client.properties;

import lombok.Getter;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.properties.PropertyUpdateEvent;

@Getter
public class ClientPropertyUpdateEvent extends PropertyUpdateEvent<Client> {

    /** Whether the value was read from the database, so there is nothing to save. */
    private final boolean stored;

    public ClientPropertyUpdateEvent(Client container, String property, Object newValue, Object oldValue) {
        this(container, property, newValue, oldValue, false);
    }

    public ClientPropertyUpdateEvent(Client container, String property, Object newValue, Object oldValue, boolean stored) {
        super(container, property, newValue, oldValue);
        this.stored = stored;
    }
}
