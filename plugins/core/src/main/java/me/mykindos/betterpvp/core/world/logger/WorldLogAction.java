package me.mykindos.betterpvp.core.world.logger;

public enum WorldLogAction {
    BLOCK_BREAK,
    BLOCK_PLACE,
    BLOCK_EXPLODE,
    BLOCK_DISPENSE,
    BLOCK_DROP_ITEM,
    BLOCK_PICKUP_ITEM,
    BLOCK_MOVE_ITEM,
    ITEM_DESPAWN,
    ENTITY_DROP_ITEM,
    ENTITY_PICKUP_ITEM,
    CONTAINER_DEPOSIT_ITEM,
    CONTAINER_WITHDRAW_ITEM;

    /**
     * Reads an action as stored in world_logs, where a despawn may be stored under the misspelt ITEM_DEPSAWN until the
     * logs are purged.
     */
    public static WorldLogAction fromStored(String action) {
        return "ITEM_DEPSAWN".equals(action) ? ITEM_DESPAWN : valueOf(action);
    }
}
