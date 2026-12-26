package me.mykindos.betterpvp.clans.world.camp.storage;

import lombok.Value;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

/** One marked chest in a structure's build as it stands. */
@Value
public class CampChest {

    PlacedStructure structure;
    int x;
    int y;
    int z;

    public boolean isAt(@NotNull Block block) {
        return block.getX() == x && block.getY() == y && block.getZ() == z;
    }
}
