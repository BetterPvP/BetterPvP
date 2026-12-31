package me.mykindos.betterpvp.core.world.construction.view;

import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * A tower of storeys with a crane on top, two blocks wide. While work goes on, the crane keeps lifting a load on the
 * side away from the building.
 */
final class HoistTower {

    /** The height of a storey, in blocks. */
    static final int STOREY = 3;
    /** How far the crane's hook hangs from the middle of the tower. */
    static final double HOOK_REACH = 2.7;

    private static final double HOOK_HEIGHT = 2.5;
    private static final double LOAD_HEIGHT = 0.9;
    private static final int LIFT_SECONDS = 4;
    private static final int CYCLE_SECONDS = 12;

    private final HoistSpot spot;
    private final Consumer<SceneSpawn> spawner;
    private final List<SceneObject> pieces = new ArrayList<>();
    private final HoistPiece crane;
    private final HoistPiece rope = new HoistPiece("rope", 0);
    private final HoistPiece load;
    private int storeys;
    private boolean lifted;
    private int second = ThreadLocalRandom.current().nextInt(CYCLE_SECONDS);

    /** @param spawner puts a piece into the world */
    HoistTower(@NotNull HoistSpot spot, @NotNull Consumer<SceneSpawn> spawner) {
        this.spot = spot;
        this.spawner = spawner;
        this.crane = new HoistPiece("crane", 0);
        this.load = new HoistPiece(ThreadLocalRandom.current().nextBoolean() ? "load_stone" : "load_timber", 0);
        add(crane, spot.getBase());
        if (spot.getLoad() != null) {
            add(rope, spot.getLoad());
            add(load, spot.getLoad());
        }
    }

    /** Adds the storeys it needs to stand above a wall whose top is at {@code wallTop}. It never gets lower. */
    void raise(int wallTop) {
        final int needed = Math.clamp(Math.floorDiv(wallTop - spot.getGround(), STOREY) + 1, 1, spot.getStoreys());
        if (needed <= storeys) {
            return;
        }
        while (storeys < needed) {
            add(new HoistPiece(storeys % 2 == 0 ? "tower_a" : "tower_b", heightOf(storeys)), spot.getBase());
            storeys++;
        }
        crane.move(heightOf(storeys), 1, 0);
        hang(0);
    }

    /** Lifts the load and lets it down again. Called once a second while work goes on. */
    void work() {
        second = (second + 1) % CYCLE_SECONDS;
        if (second % (CYCLE_SECONDS / 2) == 0) {
            lifted = !lifted;
            hang(LIFT_SECONDS * 20);
        }
    }

    void remove() {
        pieces.forEach(SceneObject::remove);
        pieces.clear();
    }

    /** Hangs the load from the hook, near it or on the ground. */
    private void hang(int ticks) {
        if (spot.getLoad() == null) {
            return;
        }
        final double hook = spot.getGround() + storeys * STOREY + HOOK_HEIGHT - spot.getLoad().getY();
        final double height = lifted ? hook - LOAD_HEIGHT - 0.5 : 0;
        load.move(height, 1, ticks);
        rope.move(height + LOAD_HEIGHT, hook - height - LOAD_HEIGHT, ticks);
    }

    private double heightOf(int storey) {
        return spot.getGround() + storey * STOREY - spot.getBase().getY();
    }

    private void add(@NotNull HoistPiece piece, @NotNull Location at) {
        pieces.add(piece);
        spawner.accept(new SceneSpawn(piece, at, where -> where.getWorld().spawn(where, ItemDisplay.class)));
    }
}
