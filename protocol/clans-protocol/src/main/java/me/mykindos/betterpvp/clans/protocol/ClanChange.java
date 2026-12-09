package me.mykindos.betterpvp.clans.protocol;

import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Announces that the service applied a mutation. It carries which clans to re-read, and no clan state beyond what an
 * op says it carries, so losing one costs a stale copy until the server notices the gap in {@link #getSequence()} and
 * never a wrong write.
 */
@Value
public class ClanChange {

    /**
     * Increases by one per applied mutation, in the order the service applied them, and carries on across service
     * restarts. A server that sees a number skipped missed a change.
     */
    long sequence;
    @NotNull ClanOp op;
    @NotNull List<Long> clans;
    /** What the mutation produced, for the ops that say their change carries it. */
    @Nullable String value;

    public ClanChange(long sequence, @NotNull ClanOp op, @NotNull List<Long> clans) {
        this(sequence, op, clans, null);
    }

    public ClanChange(long sequence, @NotNull ClanOp op, @NotNull List<Long> clans, @Nullable String value) {
        this.sequence = sequence;
        this.op = op;
        this.clans = clans;
        this.value = value;
    }

    public @NotNull Map<String, String> toPayload() {
        final Map<String, String> payload = new HashMap<>();
        payload.put("sequence", Long.toString(sequence));
        payload.put("op", op.name());
        payload.put("clans", clans.stream().map(String::valueOf).collect(Collectors.joining(",")));
        if (value != null) {
            payload.put("value", value);
        }
        return payload;
    }

    public static @NotNull ClanChange fromPayload(@NotNull Map<String, String> payload) {
        final List<Long> clans = Arrays.stream(payload.getOrDefault("clans", "").split(","))
                .filter(id -> !id.isBlank())
                .map(Long::parseLong)
                .toList();
        return new ClanChange(Long.parseLong(payload.get("sequence")), ClanOp.valueOf(payload.get("op")), clans,
                payload.get("value"));
    }
}
