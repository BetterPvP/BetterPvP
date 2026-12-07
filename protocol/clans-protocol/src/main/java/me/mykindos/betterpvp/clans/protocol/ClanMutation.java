package me.mykindos.betterpvp.clans.protocol;

import lombok.Builder;
import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * One change to a clan, as a flat map of strings so any bus can carry it. Which fields an op reads is up to the op:
 * relations name {@code other}, member ops name {@code member}, and so on. Unused fields stay {@code null}.
 */
@Value
@Builder(toBuilder = true)
public class ClanMutation {

    private static final String PROPERTY_PREFIX = "property.";
    private static final String AMOUNT_PREFIX = "amount.";

    @NotNull ClanOp op;
    /**
     * Names this write across retries. The service answers a request it already applied with the answer it gave, so a
     * server that heard nothing can ask again without the write landing twice.
     */
    @Nullable String request;
    long clan;
    @Nullable Long other;
    @Nullable UUID member;
    /** The player who made the change, recorded with the clan's event. Null when no player did. */
    @Nullable UUID actor;
    @Nullable String rank;
    @Nullable String name;
    @Nullable Integer realm;
    /** Trusted for {@link ClanOp#TRUST}, allowed for {@link ClanOp#CAMP_PERMISSION}. */
    @Nullable Boolean flag;
    /** Which permission table a {@link ClanOp#CAMP_PERMISSION} edits. */
    @Nullable String scope;
    /** The permitted action a {@link ClanOp#CAMP_PERMISSION} edits. */
    @Nullable String action;
    /** The new core location, banner, vault, mailbox, chunk or dominance, as its op describes. */
    @Nullable String value;
    /** The properties a {@link ClanOp#PROPERTIES} sets, or a {@link ClanOp#PROPERTIES_ADD} adds to, by name. */
    @Nullable Map<String, String> properties;
    /** What a {@link ClanOp#PROPERTIES} adds to counted properties after setting {@link #properties}, by name. */
    @Nullable Map<String, String> amounts;
    /** The clans an {@link ClanOp#ENERGY_DRAIN} drains. */
    @Nullable List<Long> clans;

    public @NotNull Map<String, String> toPayload() {
        final Map<String, String> payload = new HashMap<>();
        payload.put("op", op.name());
        payload.put("clan", Long.toString(clan));
        putIfPresent(payload, "request", request);
        putIfPresent(payload, "other", other);
        putIfPresent(payload, "member", member);
        putIfPresent(payload, "actor", actor);
        putIfPresent(payload, "rank", rank);
        putIfPresent(payload, "name", name);
        putIfPresent(payload, "realm", realm);
        putIfPresent(payload, "flag", flag);
        putIfPresent(payload, "scope", scope);
        putIfPresent(payload, "action", action);
        putIfPresent(payload, "value", value);
        if (clans != null) {
            payload.put("clans", clans.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        if (properties != null) {
            properties.forEach((property, propertyValue) -> payload.put(PROPERTY_PREFIX + property, propertyValue));
        }
        if (amounts != null) {
            amounts.forEach((property, amount) -> payload.put(AMOUNT_PREFIX + property, amount));
        }
        return payload;
    }

    public static @NotNull ClanMutation fromPayload(@NotNull Map<String, String> payload) {
        final Map<String, String> properties = prefixed(payload, PROPERTY_PREFIX);
        final Map<String, String> amounts = prefixed(payload, AMOUNT_PREFIX);
        return ClanMutation.builder()
                .op(ClanOp.valueOf(required(payload, "op")))
                .request(payload.get("request"))
                .clan(Long.parseLong(required(payload, "clan")))
                .other(Optional.ofNullable(payload.get("other")).map(Long::parseLong).orElse(null))
                .member(Optional.ofNullable(payload.get("member")).map(UUID::fromString).orElse(null))
                .actor(Optional.ofNullable(payload.get("actor")).map(UUID::fromString).orElse(null))
                .rank(payload.get("rank"))
                .name(payload.get("name"))
                .realm(Optional.ofNullable(payload.get("realm")).map(Integer::parseInt).orElse(null))
                .flag(Optional.ofNullable(payload.get("flag")).map(Boolean::parseBoolean).orElse(null))
                .scope(payload.get("scope"))
                .action(payload.get("action"))
                .value(payload.get("value"))
                .properties(properties.isEmpty() ? null : properties)
                .amounts(amounts.isEmpty() ? null : amounts)
                .clans(Optional.ofNullable(payload.get("clans")).map(ClanMutation::ids).orElse(null))
                .build();
    }

    private static @NotNull Map<String, String> prefixed(@NotNull Map<String, String> payload, @NotNull String prefix) {
        final Map<String, String> found = new HashMap<>();
        payload.forEach((key, value) -> {
            if (key.startsWith(prefix)) {
                found.put(key.substring(prefix.length()), value);
            }
        });
        return Map.copyOf(found);
    }

    private static @NotNull List<Long> ids(@NotNull String joined) {
        return Arrays.stream(joined.split(",")).filter(id -> !id.isBlank()).map(Long::parseLong).toList();
    }

    private static void putIfPresent(@NotNull Map<String, String> payload, @NotNull String key, @Nullable Object value) {
        if (value != null) {
            payload.put(key, value.toString());
        }
    }

    private static @NotNull String required(@NotNull Map<String, String> payload, @NotNull String key) {
        final String value = payload.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Clan mutation is missing " + key);
        }
        return value;
    }
}
