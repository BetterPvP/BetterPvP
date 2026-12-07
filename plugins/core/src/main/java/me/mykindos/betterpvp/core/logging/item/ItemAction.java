package me.mykindos.betterpvp.core.logging.item;

/**
 * A step in a unique item's trail, stored as the {@code item_action} type of {@code item_events}.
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
    AUCTION_CANCEL
}
