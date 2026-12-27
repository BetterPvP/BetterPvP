package me.mykindos.betterpvp.core.loot.chest;

import lombok.Value;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Sound;
import org.jetbrains.annotations.Nullable;

/** What a loot chest plays as it arrives and as someone opens it. */
@Value
class ChestShow {

    static final ChestShow CAPTAIN = new ChestShow("spawn", new SoundEffect("betterpvp", "prop.loot_chest.captain_chest_land"),
            "key_open", new SoundEffect("betterpvp", "prop.loot_chest.captain_chest_open"), 0);
    static final ChestShow PLAIN = new ChestShow(null, null, "hit", new SoundEffect(Sound.BLOCK_CHEST_OPEN, 0.9f, 1f), 10);

    /** Null for one that is just there. */
    @Nullable
    String arriveClip;
    @Nullable
    SoundEffect arriveSound;
    String openClip;
    SoundEffect openSound;
    /** How many ticks after the click it is heard. */
    long openSoundDelay;
}
