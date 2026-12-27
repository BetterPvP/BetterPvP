package me.mykindos.betterpvp.core.mob.bars;

import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.model.ProgressBar;
import me.mykindos.betterpvp.core.utilities.model.ProgressColor;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Vector;

/** The health of an entity, floating where a bone of its model was when it put that on. */
final class HealthBar {

    private final LivingEntity entity;
    private final ShownModel model;
    private final Vector offset;
    private final TextDisplay display;
    private double shown = -1;

    HealthBar(LivingEntity entity, ShownModel model, Location bone) {
        this.entity = entity;
        this.model = model;
        this.offset = bone.toVector().subtract(entity.getLocation().toVector());
        this.display = entity.getWorld().spawn(entity.getLocation().add(offset), TextDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.setBillboard(Display.Billboard.CENTER);
            spawned.setTeleportDuration(1);
            spawned.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        });
        UtilEntity.setViewRangeBlocks(display, 10);
    }

    /** @return false once it is of no use, and gone */
    boolean update() {
        final AttributeInstance most = entity.getAttribute(Attribute.MAX_HEALTH);
        if (most == null || model.isRemoved() || !entity.isValid() || !display.isValid()) {
            remove();
            return false;
        }
        final double share = entity.getHealth() / most.getValue();
        if (share != shown) {
            shown = share;
            display.text(Component.text((int) entity.getHealth(), ProgressColor.of((float) share).getTextColor())
                    .appendSpace().append(ProgressBar.withLength((float) share, 7).build()));
        }
        display.teleport(entity.getLocation().add(offset));
        return true;
    }

    void remove() {
        display.remove();
    }
}
