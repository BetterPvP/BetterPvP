package me.mykindos.betterpvp.clans.world;

import lombok.Getter;
import me.mykindos.betterpvp.core.sound.model.SoundDefinition;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/** The splashes of the pack, under {@code effect/splash/}, each with the game's own sound that fits it. */
@Getter
enum SplashKind {

    PLOP(9, 1, "entity.fishing_bobber.splash", 0.1f, 1.1f),
    RINGS(14, 2, "entity.fish.swim", 0.25f, 0.8f),
    CROWN(10, 1, "entity.player.splash", 0.12f, 1.2f),
    PLUNGE(15, 1, "entity.generic.splash", 0.15f, 0.8f),
    SLAP(13, 1, "entity.player.swim", 0.2f, 0.9f),
    FOAM(14, 3, "entity.fish.swim", 0.25f, 0.6f),
    WASH(18, 2, "entity.player.swim", 0.15f, 0.7f),
    POST(11, 1, "entity.player.swim", 0.2f, 1.1f);

    private final int frames;
    /** How many times over it plays. */
    private final int loops;
    private final SoundDefinition sound;

    SplashKind(int frames, int loops, String sound, float volume, float pitch) {
        this.frames = frames;
        this.loops = loops;
        this.sound = new SoundDefinition("minecraft:" + sound, volume, pitch);
    }

    @NotNull ItemStack frame(int frame) {
        final ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey("betterpvp", "effect/splash/" + name().toLowerCase(Locale.ROOT)));
            final CustomModelDataComponent data = meta.getCustomModelDataComponent();
            data.setFloats(List.of((float) frame));
            meta.setCustomModelDataComponent(data);
        });
        return item;
    }
}
