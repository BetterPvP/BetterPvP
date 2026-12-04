package me.mykindos.betterpvp.champions.champions.skills.skills.mage.data;

import lombok.Data;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.Fissure;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Data
public class FissureCast {

    private final Fissure fissure;
    private final Player player;
    private final int level;
    private final int distance;
    /** What raising one block of the path does: the cast's interaction places it and hits who stands there. */
    private final BiConsumer<FissureCast, FissureBlock> raise;

    private Set<UUID> entitiesHit = new HashSet<>();
    private FissurePath fissurePath;

    private long startTime = System.currentTimeMillis();
    private int index;
    private boolean isFinished;

    public void process() {
        if(fissurePath == null || index >= fissurePath.getFissureBlocks().size() || UtilTime.elapsed(startTime, 20000)) {
            isFinished = true;
            return;
        }

        FissureBlock block = fissurePath.getFissureBlocks().get(index);
        raise.accept(this, block);

        index++;
    }

}
