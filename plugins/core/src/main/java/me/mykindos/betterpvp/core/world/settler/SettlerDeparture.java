package me.mykindos.betterpvp.core.world.settler;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A settler who left, kept on its roster for a while so the site can tell its owner. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SettlerDeparture {

    private String name;
    private SettlerRarity rarity;
    private long at;
}
