package me.mykindos.betterpvp.clans.world;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.world.sailing.Ocean;
import me.mykindos.betterpvp.clans.world.spawn.Spawn;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.sound.WorldSounds;
import me.mykindos.betterpvp.core.sound.model.AmbientSoundPool;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import me.mykindos.betterpvp.core.sound.model.SoundTrack;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSelector;
import me.mykindos.betterpvp.core.world.content.WorldSites;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Consumer;

/**
 * The sounds of the clans worlds: a song all over Spawn, water and gulls at every dock, and the ship under a crew at
 * sea.
 */
@Singleton
public class WorldSoundContent {

    private final WorldContentService contentService;
    private final Clans clans;
    private final WorldSites sites;
    private final WorldSounds worldSounds;
    private final SoundManager sounds;

    @Inject
    WorldSoundContent(@NotNull WorldContentService contentService, @NotNull Clans clans, @NotNull WorldSites sites,
                      @NotNull WorldSounds worldSounds, @NotNull SoundManager sounds) {
        this.contentService = contentService;
        this.clans = clans;
        this.sites = sites;
        this.worldSounds = worldSounds;
        this.sounds = sounds;
    }

    /**
     * Adds the sounds to the content of the worlds they belong to.
     */
    public void register() {
        contentService.register(clans, new WorldContentBinding(sites.selector(Spawn.SITE_ID),
                () -> List.of(everywhere(spawnSong()::play))));
        contentService.register(clans, new WorldContentBinding(WorldSelector.prefixed(Ocean.WORLD_PREFIX),
                () -> List.of(everywhere(shipSounds()))));
        contentService.register(clans, new WorldContentBinding(WorldSelector.any(), () -> List.of(new DockSounds())));
    }

    private @NotNull WorldContent everywhere(@NotNull Consumer<Player> starter) {
        return new WorldContent() {
            @Override
            public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
                worldSounds.add(world, scope, starter);
            }
        };
    }

    private @NotNull SoundTrack spawnSong() {
        return sounds.createTrack().loopSound("betterpvp:music.spawn", 189).volume(0.4f).build();
    }

    // The loops overlap: each file runs a second longer than its loop here, fading in and out over that second
    private @NotNull Consumer<Player> shipSounds() {
        final SoundTrack sea = sounds.createTrack().loopSound("betterpvp:ship.ambience", 27).volume(0.6f)
                .category(SoundCategory.AMBIENT).build();
        final AmbientSoundPool creaks = sounds.createAmbientPool().addSound("betterpvp:ship.creak", 0.5f, 1)
                .interval(3, 8).build();
        return player -> {
            sea.play(player);
            creaks.start(player);
        };
    }

    /** Waves from the water in the middle of each dock and gulls from the air around it, fading with the distance. */
    private final class DockSounds implements WorldContent {

        @Override
        public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
            for (CuboidRegion dock : regions.find("dock", CuboidRegion.class)) {
                final Location middle = dock.getMin().add(dock.getMax()).multiply(0.5);
                final Location water = middle.clone();
                water.setY(dock.getMin().getY());
                final float volume = reach(dock) / 16;
                final SoundTrack waves = sounds.createTrack().loopSound("betterpvp:dock.waves", 19).volume(volume)
                        .category(SoundCategory.AMBIENT).build();
                final AmbientSoundPool gulls = sounds.createAmbientPool().addSound("betterpvp:dock.gull", volume, 1)
                        .interval(60, 150).build();
                final List<Location> gullSpots = gullSpots(dock, middle);
                worldSounds.add(world, scope, player -> {
                    waves.play(water, player);
                    gullSpots.forEach(spot -> gulls.start(spot, player));
                });
            }
        }

        /** Four places in the air, halfway from the middle of a dock to its corners. */
        private static @NotNull List<Location> gullSpots(@NotNull CuboidRegion dock, @NotNull Location middle) {
            final Location size = dock.getMax().subtract(dock.getMin());
            final double x = size.getX() / 4;
            final double z = size.getZ() / 4;
            return List.of(middle.clone().add(x, 0, z), middle.clone().add(-x, 0, z),
                    middle.clone().add(x, 0, -z), middle.clone().add(-x, 0, -z));
        }

        /** How far a dock is heard from its middle, in blocks: 16 past its longest side. */
        private static float reach(@NotNull CuboidRegion dock) {
            final Location size = dock.getMax().subtract(dock.getMin());
            return (float) Math.max(size.getX(), size.getZ()) / 2 + 16;
        }
    }
}
