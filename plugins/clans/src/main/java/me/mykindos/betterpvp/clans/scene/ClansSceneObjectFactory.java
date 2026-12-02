package me.mykindos.betterpvp.clans.scene;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.transport.TravelHub;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.npc.NPC;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

@Singleton
public class ClansSceneObjectFactory extends SceneObjectFactory {

    private final TravelHub travelHub;

    @Inject
    ClansSceneObjectFactory(SceneObjectRegistry registry, TravelHub travelHub) {
        super("clans", registry);
        this.travelHub = travelHub;
    }

    @Override
    public String[] getTypes() {
        return new String[] { "traveler" };
    }

    @Override
    public NPC spawnDefault(@NotNull Location location, @NotNull String type) {
        return switch (type) {
            // Chunk-managed: the backing entity is (re)spawned when the NPC's chunk loads, so it survives chunk cycling.
            case "traveler" -> spawn(
                    new TravelerNPC(this, "Travel Hub", "Tavish", "npc_librarian", travelHub),
                    location, this::backingEntity);
            default -> throw new IllegalArgumentException("Invalid clans NPC type: " + type);
        };
    }
}
