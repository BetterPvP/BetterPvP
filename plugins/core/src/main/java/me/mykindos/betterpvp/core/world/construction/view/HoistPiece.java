package me.mykindos.betterpvp.core.world.construction.view;

import me.mykindos.betterpvp.core.scene.SceneObject;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One model of a hoist tower, which can slide up and down and stretch without its body moving. */
final class HoistPiece extends SceneObject {

    private final String model;
    private double height;
    private double stretch = 1;

    /** @param model a model of the pack, under {@code furniture/scaffold/hoist/} */
    HoistPiece(@NotNull String model, double height) {
        this.model = model;
        this.height = height;
    }

    @Override
    protected void onInit() {
        final ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> meta.setItemModel(new NamespacedKey("betterpvp", "furniture/scaffold/hoist/" + model)));
        final ItemDisplay display = (ItemDisplay) getEntity();
        display.setItemStack(item);
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        pose(0);
    }

    /**
     * @param height  how far above its body it is drawn, in blocks
     * @param stretch how many times its own height it is drawn
     * @param ticks   how long it takes to get there
     */
    void move(double height, double stretch, int ticks) {
        this.height = height;
        this.stretch = stretch;
        if (isMaterialized()) {
            pose(ticks);
        }
    }

    private void pose(int ticks) {
        final ItemDisplay display = (ItemDisplay) getEntity();
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(new Transformation(new Vector3f(0, (float) height, 0), new Quaternionf(),
                new Vector3f(1, (float) stretch, 1), new Quaternionf()));
    }
}
