package me.mykindos.betterpvp.core.utilities.model;

import com.google.common.base.Preconditions;
import lombok.Getter;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;

@Getter
public class SoundEffect {

    public static final SoundEffect HIGH_PITCH_PLING = new SoundEffect(org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 1.6F);
    public static final SoundEffect LOW_PITCH_PLING = new SoundEffect(org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 0.6F);
    public static final SoundEffect WRONG_ACTION = new SoundEffect(org.bukkit.Sound.ENTITY_ITEM_BREAK, 0.6F);
    public static final SoundEffect MENU_OPEN = new SoundEffect("betterpvp", "ui.menu.open");
    public static final SoundEffect MENU_CLOSE = new SoundEffect("betterpvp", "ui.menu.close");
    public static final SoundEffect MENU_CLICK = new SoundEffect("betterpvp", "ui.menu.click");

    private final Sound sound;

    public SoundEffect(final org.bukkit.Sound sound, final float pitch, final float volume) {
        this(Sound.sound(sound, Sound.Source.MASTER, volume, pitch));
    }

    public SoundEffect(final org.bukkit.Sound sound, final float pitch) {
        this(sound, pitch, 1F);
    }

    public SoundEffect(final org.bukkit.Sound sound) {
        this(sound, 1F, 1F);
    }

    public SoundEffect(final String namespace, final String key, final float pitch, final float volume) {
        //noinspection PatternValidation
        this.sound = Sound.sound(Key.key(namespace, key), net.kyori.adventure.sound.Sound.Source.MASTER, volume, pitch);
    }

    public SoundEffect(final String namespace, final String key, final float pitch) {
        this(namespace, key, pitch, 1F);
    }

    public SoundEffect(final String namespace, final String key) {
        this(namespace, key, 1F, 1F);
    }

    public SoundEffect(final Sound sound) {
        this.sound = sound;
    }

    /**
     * Combines several effects into one that plays them all together as a single cue (see {@link LayeredSoundEffect}).
     *
     * @param effects the effects to layer; at least one
     * @return a {@link SoundEffect} that fans every play out to each member
     */
    public static SoundEffect layered(final SoundEffect... effects) {
        Preconditions.checkArgument(effects.length > 0, "At least one sound effect must be provided");
        return layered(List.of(effects));
    }

    /**
     * List form of {@link #layered(SoundEffect...)}.
     *
     * @param effects the effects to layer; at least one
     * @return a {@link SoundEffect} that fans every play out to each member
     */
    public static SoundEffect layered(final List<SoundEffect> effects) {
        Preconditions.checkArgument(!effects.isEmpty(), "At least one sound effect must be provided");
        return new LayeredSoundEffect(effects);
    }

    /**
     * Plays the sound effect to all players at a location
     *
     * @param location The location to play the sound effect at
     */
    public void play(final Location location) {
        location.getWorld().playSound(location, this.sound.name().asString(), this.sound.volume(), this.sound.pitch());
    }

    /**
     * Plays a sound effect to an audience at their location
     *
     * @param audience The audience to play the sound effect to
     */
    public void play(final Audience audience) {
        audience.playSound(this.sound);
    }

    public void broadcast() {
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            onlinePlayer.playSound(this.sound);
        }
    }

    public void broadcast(Sound.Emitter emitter) {
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            onlinePlayer.playSound(this.sound, emitter);
        }
    }

    public void play(final Audience audience, final Sound.Emitter emitter) {
        audience.playSound(this.sound, emitter);
    }

    /**
     * Plays a sound effect to a player at a location
     *
     * @param audience   The player to play the sound effect to
     * @param location The location to play the sound effect at
     */
    public void play(final Audience audience, final Location location) {
        Sound sound = Sound.sound(this.sound.name(), this.sound.source(), this.sound.volume(), this.sound.pitch());
        audience.playSound(sound, location.getX(), location.getY(), location.getZ());
    }

}
