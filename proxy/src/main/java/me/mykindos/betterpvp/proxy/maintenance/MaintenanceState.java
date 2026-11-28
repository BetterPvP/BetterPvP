package me.mykindos.betterpvp.proxy.maintenance;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** The maintenance flag and lists as the store last reported them. Off and empty until it does. */
public class MaintenanceState {

    private final Map<MaintenanceList, Set<String>> lists = new EnumMap<>(MaintenanceList.class);
    private volatile boolean enabled;
    private volatile Runnable onClosed = () -> {
    };

    public MaintenanceState() {
        for (MaintenanceList list : MaintenanceList.values()) {
            lists.put(list, ConcurrentHashMap.newKeySet());
        }
    }

    public static boolean isValidName(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{3,16}");
    }

    /** The form a name is stored and compared in. */
    public static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    /** Runs each time maintenance turns on. */
    public void onClosed(Runnable handler) {
        this.onClosed = handler;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        final boolean closing = enabled && !this.enabled;
        this.enabled = enabled;
        if (closing) {
            onClosed.run();
        }
    }

    public void add(MaintenanceList list, String name) {
        lists.get(list).add(normalize(name));
    }

    public void remove(MaintenanceList list, String name) {
        lists.get(list).remove(normalize(name));
    }

    public boolean contains(MaintenanceList list, String name) {
        return lists.get(list).contains(normalize(name));
    }

    /** Whether a player with this name can join right now. */
    public boolean admits(String name) {
        return !enabled || contains(MaintenanceList.STAFF, name) || contains(MaintenanceList.ALLOW, name);
    }

    public List<String> names(MaintenanceList list) {
        return lists.get(list).stream().sorted().toList();
    }
}
