package me.mykindos.betterpvp.core.world.construction;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One structure a holding owns: what it is, where it stands, what shape it is in and what is being done to it. */
@Data
@NoArgsConstructor
public class PlacedStructure {

    /** The kinds of saved job that nothing runs, and where each is kept once another job takes its place. */
    private static final Map<String, String> UNREAD_JOBS = Map.of(
            "FIT_UPGRADE", "upgradeJob", "ADVANCE", "advanceJob", "UPGRADE", "advanceJob");

    private UUID id;
    /** A {@link StructureType} id. */
    private String type;
    private StructurePosition position;
    private StructureCondition condition;
    private @Nullable Job job;
    /** A saved job of a kind there is not, such as an advance to a later stage. Nothing runs it, so the structure is free. */
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private @Nullable JsonNode unreadJob;
    /** When it was last knocked out, which is when one that repairs itself starts doing so. */
    private @Nullable Long disabledAt;
    /** What its containers hold, by {@link StructureStorage} slot. Null when they are all empty. */
    private @Nullable Map<String, List<String>> storage;
    /** What its record holds that nothing reads, such as its stage and the upgrades it was given, written back as it was. */
    @Setter(AccessLevel.NONE)
    private Map<String, Object> unread = new LinkedHashMap<>();

    public PlacedStructure(@NotNull UUID id, @NotNull String type, @NotNull StructurePosition position,
                           @NotNull StructureCondition condition) {
        this.id = id;
        this.type = type;
        this.position = position;
        this.condition = condition;
    }

    @JsonAnyGetter
    public @NotNull Map<String, Object> getUnread() {
        return unread;
    }

    @JsonAnySetter
    void keepUnread(@NotNull String name, @Nullable Object value) {
        unread.put(name, value);
    }

    @JsonSetter("job")
    void readJob(@NotNull JsonNode saved) throws JsonProcessingException {
        if (UNREAD_JOBS.containsKey(saved.path("kind").asText())) {
            unreadJob = saved;
        } else {
            job = SiteStorage.MAPPER.treeToValue(saved, Job.class);
        }
    }

    /** Writes a job nothing runs back where it was read from. */
    @JsonGetter("job")
    @Nullable Object writeJob() {
        return job == null ? unreadJob : job;
    }

    /** Puts {@code job} on it, moving a saved job that nothing runs aside to where it is kept. */
    @JsonIgnore
    public void setJob(@Nullable Job job) {
        if (job != null && unreadJob != null) {
            unread.put(UNREAD_JOBS.get(unreadJob.path("kind").asText()), unreadJob);
            unreadJob = null;
        }
        this.job = job;
    }

    public @NotNull StructureStatus status(long now) {
        if (condition == StructureCondition.NOT_PLACED) {
            return StructureStatus.NOT_PLACED;
        }
        if (job != null) {
            if (job.isHeld()) {
                return StructureStatus.PAUSED;
            }
            if (job.isDone(now)) {
                return StructureStatus.READY_TO_CLAIM;
            }
            if (condition == StructureCondition.DISABLED) {
                return StructureStatus.DISABLED;
            }
            return switch (job.getKind()) {
                case BUILD, MOVE -> StructureStatus.UNDER_CONSTRUCTION;
                case REPAIR -> fromCondition();
            };
        }
        return fromCondition();
    }

    private @NotNull StructureStatus fromCondition() {
        return switch (condition) {
            case UNDER_CONSTRUCTION -> StructureStatus.UNDER_CONSTRUCTION;
            case ACTIVE -> StructureStatus.ACTIVE;
            case DISABLED -> StructureStatus.DISABLED;
            case NEEDS_REPAIR -> StructureStatus.NEEDS_REPAIR;
            case NOT_PLACED -> StructureStatus.NOT_PLACED;
        };
    }
}
