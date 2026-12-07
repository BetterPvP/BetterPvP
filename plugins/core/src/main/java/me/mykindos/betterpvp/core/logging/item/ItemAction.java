package me.mykindos.betterpvp.core.logging.item;

/**
 * A step in a unique item's trail, stored as the {@code item_action} type of {@code item_events}. The staff menus show
 * each one as the log action {@link #PREFIX} followed by its name, the action the item log formatters handle.
 */
public enum ItemAction {
    CONTAINER_STORE,
    RETRIEVE,
    CONTAINER_BREAK,
    CONTAINER_EXPLODE,
    PICKUP,
    INVENTORY_PICKUP,
    INVENTORY_MOVE,
    DROP,
    DESPAWN,
    SPAWN,
    LOOT_SPAWN,
    DEATH,
    DEATH_PLAYER,
    LOGIN,
    LOGOUT,
    INVSEE_PUT,
    INVSEE_RETRIEVE,
    BUY,
    SELL,
    CLEAR,
    BLOCK_DISPENSE,
    AUCTION_CREATE,
    AUCTION_BUY,
    AUCTION_CANCEL;

    /** What the menus put before an action's name, and how they ask for the item trail. */
    public static final String PREFIX = "ITEM_";

    /** The log action the item formatters know this step by. */
    public String logAction() {
        return PREFIX + name();
    }
}
