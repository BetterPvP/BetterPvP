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
    /** Trait ids, in the order they were rolled. */
    private List<String> traits = new ArrayList<>();
    /** From -100 to 100, where 0 is neutral. */
    private int morale;
    /** When its morale last fell low enough to leave over, or 0 while it is not that low. */
    private long unhappySince;
    /** The workplace it is assigned to, or null when it has none. */
    private @Nullable String assignment;
    /** How many jobs it has seen through to the end. */
    private int jobsFinished;
    private long joinedAt;
    /** When {@link #getState()} last changed. */
    private long stateSince;

    public boolean hasProfession(@NotNull String profession) {
        return profession.equals(this.profession);
    }

    public boolean hasTrait(@NotNull String trait) {
        return traits.contains(trait);
    }

    public @NotNull SettlerState getState() {
        return assignment == null ? SettlerState.IDLE : SettlerState.WORKING;
    }

    /** Puts it to work at {@code workplace}, or leaves it idle for null. */
    public void assign(@Nullable String workplace, long now) {
        final SettlerState before = getState();
        assignment = workplace;
        if (getState() != before) {
            stateSince = now;
        }
    }
}
