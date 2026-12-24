package me.mykindos.betterpvp.core.world.settler;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One person living at a site. It is data only, kept in its owner's record, so a settler outlives the world it walks
 * around in.
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Settler {

    private UUID id;
    private String name;
    /** Translation key of the line about where it came from. */
    private String history;
    /** What that line fills in. */
    private List<String> historyArgs = new ArrayList<>();
    private SettlerRarity rarity = SettlerRarity.COMMON;
    private SettlerKind kind = SettlerKind.RESIDENT;
    /** The workplace it is assigned to, or null when it has none. */
    private @Nullable String assignment;
    private long joinedAt;

    /** Reads a record that names a profession instead of a kind. */
    @JsonSetter("profession")
    void readProfession(@Nullable String profession) {
        kind = "builder".equals(profession) ? SettlerKind.WORKER : SettlerKind.RESIDENT;
    }

    @JsonIgnore
    public boolean isWorker() {
        return kind == SettlerKind.WORKER;
    }

    public @NotNull SettlerState getState() {
        return assignment == null ? SettlerState.IDLE : SettlerState.WORKING;
    }
}
