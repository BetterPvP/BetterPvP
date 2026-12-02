package me.mykindos.betterpvp.proxy.maintenance;

/** The players who can still join while maintenance is on. Staff can also change maintenance. */
public enum MaintenanceList {

    STAFF("staff"),
    ALLOW("allow");

    private final String key;

    MaintenanceList(String key) {
        this.key = key;
    }

    /** The first token of each entry's key, and the word used for the list in commands. */
    public String key() {
        return key;
    }
}
