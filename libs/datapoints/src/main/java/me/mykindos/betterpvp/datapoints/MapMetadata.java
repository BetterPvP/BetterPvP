package me.mykindos.betterpvp.datapoints;

import lombok.Builder;
import lombok.Data;
import lombok.extern.jackson.Jacksonized;

import java.util.Set;
import java.util.UUID;

/** What a world's {@code metadata.json} says about it. A field that the file leaves out is null, apart from the height. */
@Data
@Builder
@Jacksonized
public class MapMetadata {

    private String name;
    private Set<UUID> authors;
    private String gameMode;
    @Builder.Default
    private int maxHeight = 100;
}
