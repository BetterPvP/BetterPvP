package me.mykindos.betterpvp.core.world.construction;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonInclude;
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

    private UUID id;
    /** A {@link StructureType} id. */
    private String type;
    /** The stage it stands at now. Advancing moves it on only once claimed. */
    @JsonAlias("version")
    private int stage;
    private StructurePosition position;
    private StructureCondition condition;
    private @Nullable Job job;
    /** A saved job that was fitting an upgrade. Nothing runs it, so the structure is free. */
    @Getter(AccessLevel.NONE)
    private @Nullable JsonNode upgradeJob;
    /** When it was last knocked out, which is when one that repairs itself starts doing so. */
    private @Nullable Long disabledAt;
    /** What its containers hold, by {@link StructureStorage} slot. Null when they are all empty. */
    private @Nullable Map<String, List<String>> storage;
    /** What its record holds that nothing reads, such as the upgrades it was given, written back as it was. */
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
        if ("FIT_UPGRADE".equals(saved.path("kind").asText())) {
            upgradeJob = saved;
        } else {
            job = SiteStorage.MAPPER.treeToValue(saved, Job.class);
        }
    }

    /** Writes a job that was fitting an upgrade back where it was read from, until another job takes its place. */
    @JsonGetter("job")
    @Nullable Object writeJob() {
        return job == null ? upgradeJob : job;
    }

    @JsonGetter("upgradeJob")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Nullable JsonNode writeUpgradeJob() {
        return job == null ? null : upgradeJob;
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
                case ADVANCE -> StructureStatus.ADVANCING;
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
