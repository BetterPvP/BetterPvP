package me.mykindos.betterpvp.core.world.settler;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
    /** Its profession id, or null for a settler with none. */
    private @Nullable String profession;
    /** Which of its profession's specialties it has, or null when the profession has none. */
    private @Nullable String specialty;
    /** The workplace it is assigned to, or null when it has none. */
    private @Nullable String assignment;
    private long joinedAt;

    public boolean hasProfession(@NotNull String profession) {
        return profession.equals(this.profession);
    }

    public @NotNull SettlerState getState() {
        return assignment == null ? SettlerState.IDLE : SettlerState.WORKING;
    }
}
