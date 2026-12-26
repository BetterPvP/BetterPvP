package me.mykindos.betterpvp.datapoints;

import lombok.Builder;
import lombok.NonNull;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

import java.util.HashSet;
import java.util.Set;

@Value
@Builder
@Jacksonized
public class RegionOptions {

    @Builder.Default
    @NonNull RegionColor color = RegionColor.WHITE;

    @Builder.Default
    @NonNull Set<String> tags = new HashSet<>();
}
