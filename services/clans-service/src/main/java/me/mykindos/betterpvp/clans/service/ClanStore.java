package me.mykindos.betterpvp.clans.service;

import lombok.Value;
import me.mykindos.betterpvp.clans.protocol.ClanCounters;
import me.mykindos.betterpvp.clans.protocol.ClanDrains;
import me.mykindos.betterpvp.clans.protocol.ClanEventFacts;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.protocol.ClanRanks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Writes clan mutations to Postgres, each in its own transaction. Callers apply one mutation at a time, which is what
 * makes concurrent edits from different servers land in the order they arrived.
 */
public class ClanStore {

    private static final String UNIQUE_VIOLATION = "23505";

    private final DataSource dataSource;
    private final EventIds eventIds = new EventIds();

    public ClanStore(@NotNull DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * @return the change's number, one more than the change before it across restarts too, and what the op produced.
     *         A request already applied is answered as it was the first time, marked as a repeat, and not applied again.
     */
    public @NotNull Applied apply(@NotNull ClanMutation mutation) throws ClanRefusal, SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                final String request = mutation.getRequest();
                final Applied before = request == null ? null : answered(connection, request);
                if (before != null) {
                    connection.rollback();
                    return before;
                }
                final String result;
                if (mutation.getOp() == ClanOp.ENERGY_DRAIN) {
                    result = drainEnergy(connection, required(mutation.getClans()), required(mutation.getValue()));
                } else {
                    final ClanEventFacts event = ClanEventFacts.of(mutation);
                    // Read before the change, so a disbanded clan's event still names it
                    final String clanName = event == null || mutation.getName() != null
                            ? mutation.getName()
                            : text(connection, "SELECT name FROM clans WHERE id = ?", mutation.getClan());
                    write(connection, mutation);
                    if (event != null) {
                        record(connection, event, clanName);
                    }
                    result = null;
                }
                final long sequence = nextSequence(connection);
                if (request != null) {
                    remember(connection, request, sequence, result);
                }
                connection.commit();
                return new Applied(sequence, result, false);
            } catch (ClanRefusal | SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    private static @Nullable Applied answered(@NotNull Connection connection, @NotNull String request)
            throws SQLException {
        try (PreparedStatement statement = prepare(connection,
                "SELECT sequence, value FROM clan_requests WHERE id = ?", request);
             ResultSet result = statement.executeQuery()) {
            return result.next() ? new Applied(result.getLong(1), result.getString(2), true) : null;
        }
    }

    /** A server asks again within seconds, so an answer is kept for an hour and older ones are cleared now and then. */
    private static void remember(@NotNull Connection connection, @NotNull String request, long sequence,
                                 @Nullable String value) throws SQLException {
        update(connection, "INSERT INTO clan_requests (id, sequence, value) VALUES (?, ?, ?)", request, sequence, value);
        if (sequence % 1000 == 0) {
            update(connection, "DELETE FROM clan_requests WHERE created_at < now() - INTERVAL '1 hour'");
        }
    }

    private void write(@NotNull Connection connection, @NotNull ClanMutation mutation) throws ClanRefusal, SQLException {
        final long clan = mutation.getClan();
        if (mutation.getOp() != ClanOp.CREATE) {
            requireClan(connection, clan);
        }

        switch (mutation.getOp()) {
            case CREATE -> create(connection, mutation);
            case DISBAND -> update(connection, "DELETE FROM clans WHERE id = ?", clan);
            case RENAME -> update(connection, "UPDATE clans SET name = ? WHERE id = ?", required(mutation.getName()), clan);
            case MEMBER_ADD -> addMember(connection, clan, required(mutation.getMember()), required(mutation.getRank()));
            case MEMBER_REMOVE -> update(connection, "DELETE FROM clan_members WHERE clan = ? AND member = ?",
                    clan, required(mutation.getMember()).toString());
            case MEMBER_PROMOTE -> stepRank(connection, clan, required(mutation.getMember()), 1, mutation.getRank());
            case MEMBER_DEMOTE -> stepRank(connection, clan, required(mutation.getMember()), -1, mutation.getRank());
            case LEADER_TRANSFER -> transferLeadership(connection, clan, required(mutation.getMember()),
                    required(mutation.getValue()));
            case ALLY -> pair(connection, mutation, """
                    INSERT INTO clan_alliances (clan, ally_clan, trusted) VALUES (?, ?, 0)
                    ON CONFLICT (clan, ally_clan) DO NOTHING""");
            case UNALLY -> pair(connection, mutation, "DELETE FROM clan_alliances WHERE clan = ? AND ally_clan = ?");
            case TRUST -> trust(connection, mutation);
            case ENEMY -> pair(connection, mutation, """
                    INSERT INTO clan_enemies (clan, enemy_clan, dominance) VALUES (?, ?, 0)
                    ON CONFLICT (clan, enemy_clan) DO NOTHING""");
            case UNENEMY -> pair(connection, mutation, "DELETE FROM clan_enemies WHERE clan = ? AND enemy_clan = ?");
            case CAMP_PERMISSION -> update(connection, """
                            INSERT INTO clan_camp_permissions (clan, scope, rank, action, allowed) VALUES (?, ?, ?, ?, ?)
                            ON CONFLICT (clan, scope, rank, action) DO UPDATE SET allowed = EXCLUDED.allowed""",
                    clan, required(mutation.getScope()), Objects.requireNonNullElse(mutation.getRank(), ""),
                    Objects.requireNonNullElse(mutation.getAction(), ""), Boolean.TRUE.equals(mutation.getFlag()));
            case PROPERTIES -> {
                if (mutation.getProperties() == null && mutation.getAmounts() == null) {
                    throw new ClanRefusal("The mutation sets no properties");
                }
                properties(connection, clan, Objects.requireNonNullElse(mutation.getProperties(), Map.of()));
                addProperties(connection, clan, Objects.requireNonNullElse(mutation.getAmounts(), Map.of()));
            }
            case PROPERTIES_ADD -> addProperties(connection, clan, required(mutation.getProperties()));
            case ENERGY_DRAIN -> throw new IllegalStateException("An energy drain is applied on its own");
            case CORE -> update(connection, "UPDATE clans SET home = ? WHERE id = ?",
                    Objects.requireNonNullElse(mutation.getValue(), ""), clan);
            case BANNER -> update(connection, "UPDATE clan_metadata SET banner = ? WHERE clan = ?",
                    required(mutation.getValue()), clan);
            case VAULT -> update(connection, "UPDATE clan_metadata SET vault = ? WHERE clan = ?",
                    required(mutation.getValue()), clan);
            case MAILBOX -> update(connection, "UPDATE clan_metadata SET mailbox = ? WHERE clan = ?",
                    required(mutation.getValue()), clan);
            case CLAIM -> claim(connection, clan, required(mutation.getValue()));
            case UNCLAIM -> update(connection, "DELETE FROM clan_territory WHERE clan = ? AND chunk = ?",
                    clan, required(mutation.getValue()));
            case DOMINANCE -> dominance(connection, clan, required(mutation.getOther()), required(mutation.getValue()));
            case DOMINANCE_KILL -> killDominance(connection, clan, required(mutation.getOther()),
                    required(mutation.getValue()));
            case PILLAGE -> pillage(connection, clan, required(mutation.getOther()), required(mutation.getValue()));
        }
    }

    /**
     * A change the store applied: its number, and what the op produced for the ops that answer with something. A repeat
     * was applied by an earlier ask of the same request, and was announced then.
     */
    @Value
    public static class Applied {
        long sequence;
        @Nullable String value;
        boolean repeat;
    }

    /**
     * Writes the op's event in its transaction, so it exists exactly when the change does. Players are stored by their
     * client id and the rank is the member's after the change, which a kick or leave no longer has.
     */
    private void record(@NotNull Connection connection, @NotNull ClanEventFacts event, @Nullable String clanName)
            throws SQLException {
        update(connection, """
                        INSERT INTO clan_events (id, clan, occurred, type, actor, target_client, target_clan, data)
                        VALUES (?, ?, now(), ?, (SELECT id FROM clients WHERE uuid = ?),
                                (SELECT id FROM clients WHERE uuid = ?), ?, jsonb_strip_nulls(jsonb_build_object(
                                    'clan_name', ?::text,
                                    'target_clan_name', (SELECT name FROM clans WHERE id = ?),
                                    'rank', (SELECT rank FROM clan_members WHERE clan = ? AND member = ?),
                                    'chunk', ?::text,
                                    'location', ?::text)))""",
                eventIds.next(), event.getClan(), event.getType().name(), uuid(event.getActor()),
                uuid(event.getTargetMember()), event.getTargetClan(), clanName, event.getTargetClan(),
                event.getClan(), uuid(event.rankHolder()), event.getChunk(), event.getLocation());
    }

    private static @Nullable String uuid(@Nullable UUID player) {
        return player == null ? null : player.toString();
    }

    private static long nextSequence(@NotNull Connection connection) throws SQLException {
        try (PreparedStatement statement = prepare(connection, """
                INSERT INTO clan_change_sequence (id, sequence) VALUES (1, 1)
                ON CONFLICT (id) DO UPDATE SET sequence = clan_change_sequence.sequence + 1
                RETURNING sequence""");
             ResultSet result = statement.executeQuery()) {
            result.next();
            return result.getLong(1);
        }
    }

    private void properties(@NotNull Connection connection, long clan, @NotNull Map<String, String> properties)
            throws SQLException {
        for (Map.Entry<String, String> property : properties.entrySet()) {
            update(connection, """
                    INSERT INTO clan_properties (clan, property, value) VALUES (?, ?, ?)
                    ON CONFLICT (clan, property) DO UPDATE SET value = EXCLUDED.value""",
                    clan, property.getKey(), property.getValue());
        }
    }

    private void addProperties(@NotNull Connection connection, long clan, @NotNull Map<String, String> amounts)
            throws ClanRefusal, SQLException {
        for (Map.Entry<String, String> amount : amounts.entrySet()) {
            final String property = amount.getKey();
            if (!ClanCounters.isCounter(property)) {
                throw new ClanRefusal(property + " is not a counted property");
            }
            final BigDecimal added;
            try {
                added = new BigDecimal(amount.getValue());
            } catch (NumberFormatException ex) {
                throw new ClanRefusal(property + " cannot grow by " + amount.getValue());
            }
            // LEAST and GREATEST skip a null bound, which is how a counter without one is left open.
            update(connection, """
                    INSERT INTO clan_properties (clan, property, value)
                    VALUES (?, ?, LEAST(?::numeric, GREATEST(?::numeric, ?::numeric))::text)
                    ON CONFLICT (clan, property) DO UPDATE SET value = LEAST(?::numeric, GREATEST(?::numeric,
                        COALESCE(NULLIF(clan_properties.value, ''), '0')::numeric + ?::numeric))::text""",
                    clan, property, ClanCounters.max(property), ClanCounters.min(property), added,
                    ClanCounters.max(property), ClanCounters.min(property), added);
        }
    }

    /**
     * Drains each clan once for {@code period}, and answers with the energy left of the ones this call drained. Each
     * clan is claimed for the period on its own, so a clan one server saw offline later than another is still drained
     * once. Clans that no longer exist are skipped.
     */
    private @NotNull String drainEnergy(@NotNull Connection connection, @NotNull List<Long> clans,
                                        @NotNull String period) throws ClanRefusal, SQLException {
        final long drainPeriod;
        try {
            drainPeriod = Long.parseLong(period);
        } catch (NumberFormatException ex) {
            throw new ClanRefusal("Drain period " + period + " is not a number");
        }
        // Claims each clan for the period, then sets its energy to what it held less one period's drain, in one
        // statement. A stored energy is truncated as Clan reads it, and a clan with none drains from the default.
        final Map<Long, Integer> left = new HashMap<>();
        try (PreparedStatement statement = prepare(connection, """
                WITH claimed AS (
                    INSERT INTO clan_energy_drains (clan, period) SELECT id, ? FROM clans WHERE id = ANY(?)
                    ON CONFLICT (clan) DO UPDATE SET period = EXCLUDED.period
                    WHERE clan_energy_drains.period < EXCLUDED.period
                    RETURNING clan)
                INSERT INTO clan_properties (clan, property, value)
                SELECT claimed.clan, ?, (COALESCE(trunc(NULLIF(energy.value, '')::numeric)::int, ?)
                    - GREATEST(1, (SELECT COUNT(*) FROM clan_territory t WHERE t.clan = claimed.clan))::int * ? / ?)::text
                FROM claimed
                LEFT JOIN clan_properties energy ON energy.clan = claimed.clan AND energy.property = ?
                ON CONFLICT (clan, property) DO UPDATE SET value = EXCLUDED.value
                RETURNING clan, value""", drainPeriod, connection.createArrayOf("bigint", clans.toArray()),
                ClanCounters.ENERGY, ClanCounters.DEFAULT_ENERGY, ClanCounters.ENERGY_DRAIN_PER_CHUNK_HOUR,
                ClanCounters.DRAIN_PERIODS_PER_HOUR, ClanCounters.ENERGY);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                left.put(result.getLong(1), Integer.parseInt(result.getString(2)));
            }
        }
        if (left.isEmpty()) {
            throw new ClanRefusal("Every clan asked for was already drained for period " + drainPeriod);
        }
        return ClanDrains.encode(left);
    }

    private void claim(@NotNull Connection connection, long clan, @NotNull String chunk)
            throws ClanRefusal, SQLException {
        final boolean taken = exists(connection, """
                        SELECT 1 FROM clan_territory t JOIN clans c ON c.id = t.clan
                        WHERE t.chunk = ? AND t.clan <> ? AND c.realm = (SELECT realm FROM clans WHERE id = ?)""",
                chunk, clan, clan);
        if (taken) {
            throw new ClanRefusal(chunk + " is claimed by another clan");
        }
        // The realm's unique index refuses a claim another writer made since the check above
        refuseOnConflict(chunk + " is claimed by another clan", () -> update(connection, """
                INSERT INTO clan_territory (clan, chunk, realm) SELECT ?, ?, realm FROM clans WHERE id = ?
                ON CONFLICT (clan, chunk) DO NOTHING""", clan, chunk, clan));
    }

    private void dominance(@NotNull Connection connection, long clan, long other, @NotNull String value)
            throws ClanRefusal, SQLException {
        final int dominance;
        try {
            dominance = Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new ClanRefusal("Dominance " + value + " is not a number");
        }
        final int changed = update(connection,
                "UPDATE clan_enemies SET dominance = ? WHERE clan = ? AND enemy_clan = ?", dominance, clan, other);
        if (changed == 0) {
            throw new ClanRefusal("Clans " + clan + " and " + other + " are not enemies");
        }
    }

    private void killDominance(@NotNull Connection connection, long killer, long killed, @NotNull String value)
            throws ClanRefusal, SQLException {
        final double amount;
        try {
            amount = Double.parseDouble(value);
        } catch (NumberFormatException ex) {
            throw new ClanRefusal("Dominance " + value + " is not a number");
        }
        final int killerOver = dominanceOver(connection, killer, killed);
        final int killedOver = dominanceOver(connection, killed, killer);
        final double gained = killedOver == 0 ? Math.min(100, killerOver + amount) : killerOver;
        final double lost = Math.max(0, killedOver - amount);
        update(connection, "UPDATE clan_enemies SET dominance = ? WHERE clan = ? AND enemy_clan = ?",
                (int) gained, killer, killed);
        update(connection, "UPDATE clan_enemies SET dominance = ? WHERE clan = ? AND enemy_clan = ?",
                (int) lost, killed, killer);
    }

    private void pillage(@NotNull Connection connection, long pillager, long pillaged, @NotNull String value)
            throws ClanRefusal, SQLException {
        final long finish;
        try {
            finish = Long.parseLong(value);
        } catch (NumberFormatException ex) {
            throw new ClanRefusal("Pillage end " + value + " is not a time");
        }
        requireClan(connection, pillaged);
        final long now = System.currentTimeMillis();
        update(connection, "DELETE FROM clan_pillages WHERE finish_at <= ?", now);
        if (exists(connection, "SELECT 1 FROM clan_pillages WHERE pillager = ? AND pillaged = ? FOR UPDATE",
                pillager, pillaged)) {
            throw new ClanRefusal("Clan " + pillager + " is already pillaging clan " + pillaged);
        }
        update(connection, "DELETE FROM clan_enemies WHERE clan = ? AND enemy_clan = ?", pillager, pillaged);
        update(connection, "DELETE FROM clan_enemies WHERE clan = ? AND enemy_clan = ?", pillaged, pillager);
        update(connection, "INSERT INTO clan_pillages (pillager, pillaged, started_at, finish_at) VALUES (?, ?, ?, ?)",
                pillager, pillaged, now, finish);
    }

    private int dominanceOver(@NotNull Connection connection, long clan, long other) throws ClanRefusal, SQLException {
        try (PreparedStatement select = prepare(connection,
                "SELECT dominance FROM clan_enemies WHERE clan = ? AND enemy_clan = ? FOR UPDATE", clan, other);
             ResultSet result = select.executeQuery()) {
            if (!result.next()) {
                throw new ClanRefusal("Clans " + clan + " and " + other + " are not enemies");
            }
            return result.getInt(1);
        }
    }

    private void create(@NotNull Connection connection, @NotNull ClanMutation mutation) throws ClanRefusal, SQLException {
        final long clan = mutation.getClan();
        final int realm = required(mutation.getRealm());
        final String name = required(mutation.getName());
        if (exists(connection, "SELECT 1 FROM clans WHERE realm = ? AND LOWER(name) = LOWER(?)", realm, name)) {
            throw new ClanRefusal("A clan named " + name + " already exists");
        }
        update(connection, "INSERT INTO clans (id, realm, name) VALUES (?, ?, ?)", clan, realm, name);
        update(connection, "INSERT INTO clan_metadata (clan, banner, vault, mailbox) VALUES (?, '', '', '')", clan);
        if (mutation.getMember() != null) {
            addMember(connection, clan, mutation.getMember(), ClanRanks.ORDER.getLast());
        }
    }

    private void addMember(@NotNull Connection connection, long clan, @NotNull UUID member, @NotNull String rank)
            throws ClanRefusal, SQLException {
        final boolean elsewhere = exists(connection, """
                        SELECT 1 FROM clan_members m JOIN clans c ON c.id = m.clan
                        WHERE m.member = ? AND m.clan <> ? AND c.realm = (SELECT realm FROM clans WHERE id = ?)""",
                member.toString(), clan, clan);
        if (elsewhere) {
            throw new ClanRefusal(member + " is already in another clan");
        }
        refuseOnConflict(member + " is already in another clan", () -> update(connection, """
                INSERT INTO clan_members (clan, member, rank, realm) SELECT ?, ?, ?, realm FROM clans WHERE id = ?
                ON CONFLICT (clan, member) DO UPDATE SET rank = EXCLUDED.rank""", clan, member.toString(), rank, clan));
    }

    /** @param seen the rank the issuer saw, which must still be stored, or null to step from whatever is */
    private void stepRank(@NotNull Connection connection, long clan, @NotNull UUID member, int steps,
                          @Nullable String seen) throws ClanRefusal, SQLException {
        final String current = lockRank(connection, clan, member);
        if (seen != null && !seen.equals(current)) {
            throw new ClanRefusal(member + " is " + current + " now, not " + seen);
        }
        update(connection, "UPDATE clan_members SET rank = ? WHERE clan = ? AND member = ?",
                ClanRanks.step(current, steps), clan, member.toString());
    }

    private void transferLeadership(@NotNull Connection connection, long clan, @NotNull UUID heir,
                                    @NotNull String leader) throws ClanRefusal, SQLException {
        final UUID current;
        try {
            current = UUID.fromString(leader);
        } catch (IllegalArgumentException ex) {
            throw new ClanRefusal("Leader " + leader + " is not a player");
        }
        final String top = ClanRanks.ORDER.getLast();
        if (!top.equals(lockRank(connection, clan, current))) {
            throw new ClanRefusal(current + " no longer leads clan " + clan);
        }
        lockRank(connection, clan, heir);
        update(connection, "UPDATE clan_members SET rank = ? WHERE clan = ? AND member = ?",
                ClanRanks.step(top, -1), clan, current.toString());
        update(connection, "UPDATE clan_members SET rank = ? WHERE clan = ? AND member = ?",
                top, clan, heir.toString());
    }

    /** The member's stored rank, locked until the change commits. */
    private @NotNull String lockRank(@NotNull Connection connection, long clan, @NotNull UUID member)
            throws ClanRefusal, SQLException {
        try (PreparedStatement select = prepare(connection,
                "SELECT rank FROM clan_members WHERE clan = ? AND member = ? FOR UPDATE", clan, member.toString());
             ResultSet result = select.executeQuery()) {
            if (!result.next()) {
                throw new ClanRefusal(member + " is not in clan " + clan);
            }
            return result.getString(1);
        }
    }

    private void trust(@NotNull Connection connection, @NotNull ClanMutation mutation) throws ClanRefusal, SQLException {
        final long clan = mutation.getClan();
        final long other = requireClan(connection, required(mutation.getOther()));
        final int trusted = Boolean.TRUE.equals(mutation.getFlag()) ? 1 : 0;
        final String sql = "UPDATE clan_alliances SET trusted = ? WHERE clan = ? AND ally_clan = ?";
        final int changed = update(connection, sql, trusted, clan, other) + update(connection, sql, trusted, other, clan);
        if (changed == 0) {
            throw new ClanRefusal("Clans " + clan + " and " + other + " are not allied");
        }
    }

    /** Runs {@code sql} for the relation both ways, since every relation is stored once from each side. */
    private void pair(@NotNull Connection connection, @NotNull ClanMutation mutation, @NotNull String sql)
            throws ClanRefusal, SQLException {
        final long other = requireClan(connection, required(mutation.getOther()));
        update(connection, sql, mutation.getClan(), other);
        update(connection, sql, other, mutation.getClan());
    }

    private long requireClan(@NotNull Connection connection, long clan) throws ClanRefusal, SQLException {
        if (!exists(connection, "SELECT 1 FROM clans WHERE id = ?", clan)) {
            throw new ClanRefusal("No clan " + clan);
        }
        return clan;
    }

    /** The clan {@code player} belongs to in the newest season of the realm named {@code realm}. */
    public @NotNull OptionalLong clanOf(@NotNull UUID player, @NotNull String realm) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = prepare(connection, """
                     SELECT m.clan FROM clan_members m
                     JOIN clans c ON c.id = m.clan
                     JOIN realms r ON r.id = c.realm
                     JOIN servers s ON s.id = r.server
                     WHERE m.member = ? AND s.name = ?
                       AND r.season = (SELECT MAX(newest.season) FROM realms newest WHERE newest.server = s.id)""",
                     player.toString(), realm);
             ResultSet result = statement.executeQuery()) {
            return result.next() ? OptionalLong.of(result.getLong(1)) : OptionalLong.empty();
        }
    }

    private static <T> @NotNull T required(T value) throws ClanRefusal {
        if (value == null) {
            throw new ClanRefusal("The mutation is missing a field its op needs");
        }
        return value;
    }

    /** Turns a broken unique index into a refusal, since another writer got there first. */
    private static void refuseOnConflict(@NotNull String refusal, @NotNull Write write) throws ClanRefusal, SQLException {
        try {
            write.run();
        } catch (SQLException ex) {
            if (UNIQUE_VIOLATION.equals(ex.getSQLState())) {
                throw new ClanRefusal(refusal);
            }
            throw ex;
        }
    }

    @FunctionalInterface
    private interface Write {
        void run() throws SQLException;
    }

    private static boolean exists(@NotNull Connection connection, @NotNull String sql, Object... arguments)
            throws SQLException {
        try (PreparedStatement statement = prepare(connection, sql, arguments);
             ResultSet result = statement.executeQuery()) {
            return result.next();
        }
    }

    private static @Nullable String text(@NotNull Connection connection, @NotNull String sql, Object... arguments)
            throws SQLException {
        try (PreparedStatement statement = prepare(connection, sql, arguments);
             ResultSet result = statement.executeQuery()) {
            return result.next() ? result.getString(1) : null;
        }
    }

    private static int update(@NotNull Connection connection, @NotNull String sql, Object... arguments)
            throws SQLException {
        try (PreparedStatement statement = prepare(connection, sql, arguments)) {
            return statement.executeUpdate();
        }
    }

    private static @NotNull PreparedStatement prepare(@NotNull Connection connection, @NotNull String sql,
                                                      Object... arguments) throws SQLException {
        final PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < arguments.length; i++) {
            statement.setObject(i + 1, arguments[i]);
        }
        return statement;
    }
}
