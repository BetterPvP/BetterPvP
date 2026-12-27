package me.mykindos.betterpvp.core.loot.chest;

import dev.brauw.golem.api.ShownModel;
import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.loot.AwardStrategy;
import me.mykindos.betterpvp.core.loot.Loot;
import me.mykindos.betterpvp.core.loot.LootBundle;
import me.mykindos.betterpvp.core.loot.LootContext;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Locale;

/** A model of a chest that gives out its loot item by item when someone clicks it. Only usable with Golem. */
public class LootChest extends AwardStrategy {

    /** How long a chest is there before its model starts to move, in ticks. */
    private static final long ARRIVE_CLIP = 4;
    private static final long ARRIVE_SOUND = 9;

    private final Provider<LootChestManager> manager;
    private final String model;
    private final ChestShow show;
    private final SoundEffect dropSound;
    private final long dropDelay;
    private final long dropInterval;

    public LootChest(Provider<LootChestManager> manager, String model, SoundEffect dropSound, long dropDelay, long dropInterval) {
        this(manager, model, ChestShow.PLAIN, dropSound, dropDelay, dropInterval);
    }

    LootChest(Provider<LootChestManager> manager, String model, ChestShow show, SoundEffect dropSound, long dropDelay, long dropInterval) {
        this.manager = manager;
        this.model = model.toLowerCase(Locale.ROOT);
        this.show = show;
        this.dropSound = dropSound;
        this.dropDelay = dropDelay;
        this.dropInterval = dropInterval;
    }

    @Override
    public void award(LootBundle bundle) {
        final Location location = onGround(bundle.getContext().getLocation().clone().add(0, 1, 0));
        location.setDirection(location.getDirection().multiply(-1));

        final ShownModel chest = manager.get().place(model, location);
        manager.get().whenOpened(chest, () -> open(chest, bundle));
        if (show.getArriveClip() != null) {
            later(ARRIVE_CLIP, () -> chest.getAnimations().play(Clips.of(show.getArriveClip(), 0, 0, 1, true)));
            later(ARRIVE_SOUND, () -> show.getArriveSound().play(location));
        }
    }

    /** The top of the first block below it, or the place itself above the void. A still model doesn't fall there by itself. */
    private static Location onGround(Location at) {
        final World world = at.getWorld();
        final RayTraceResult ground = world.rayTraceBlocks(at, new Vector(0, -1, 0), Math.max(1, at.getY() - world.getMinHeight()), FluidCollisionMode.NEVER, true);
        if (ground != null) {
            at.setY(ground.getHitPosition().getY());
        }
        return at;
    }

    /** Drops the items one after another. The chest is gone a second after the last. */
    private void open(ShownModel chest, LootBundle bundle) {
        chest.getAnimations().play(Clips.of(show.getOpenClip(), 0, 0, 1, true));
        later(show.getOpenSoundDelay(), () -> show.getOpenSound().play(chest.getLocation()));
        long at = dropDelay;
        for (Loot<?, ?> loot : bundle) {
            later(at, () -> dropItem(bundle, loot));
            at += dropInterval;
        }
        later(at + 20, chest::remove);
    }

    private void dropItem(LootBundle bundle, Loot<?, ?> loot) {
        final LootContext context = bundle.getContext();
        dropSound.play(context.getLocation());
        if (awardSingle(bundle, loot) instanceof Item item) {
            final Vector direction = context.getLocation().clone().getDirection().clone().multiply(0.2 + Math.random() * 0.15);
            direction.rotateAroundY(Math.toRadians(Math.random() * 25));
            direction.setY(0.2 + Math.random() * 0.15);
            item.setVelocity(direction);
        }
    }

    private static void later(long ticks, Runnable task) {
        UtilServer.runTaskLater(JavaPlugin.getPlugin(Core.class), task, ticks);
    }
}
