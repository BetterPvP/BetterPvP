package me.mykindos.betterpvp.clans.world.camp.settler.prosperity;

import lombok.Value;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;

import java.util.List;

/** What makes up a camp's Prosperity: what the settlers of each rarity add, and the total. */
@Value
public class ProsperityFactors {

    List<Factor> factors;
    int total;

    /** The settlers of one rarity, and what they add together. */
    @Value
    public static class Factor {
        SettlerRarity rarity;
        int count;
        int amount;
    }
}
