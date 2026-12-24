package me.mykindos.betterpvp.core.world.settler;

import lombok.Value;

/** What one rarity means for a settler. */
@Value
public class RarityNumbers {

    public static final RarityNumbers PLAIN = new RarityNumbers(1);

    /** What its profession stats are multiplied by. */
    double stats;
}
