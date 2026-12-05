package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.database.Database;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_MEMBERS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;

/**
 * A clan's members and their ranks, in the {@code clan_members} table.
 */
@CustomLog
@Singleton
public class ClanMemberStore {

    private final Database database;

    @Inject
    ClanMemberStore(Database database) {
        this.database = database;
    }

    public void saveClanMember(Clan clan, ClanMember member) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_MEMBERS)
                        .set(CLAN_MEMBERS.CLAN, clan.getId())
                        .set(CLAN_MEMBERS.MEMBER, member.getUuid().toString())
                        .set(CLAN_MEMBERS.RANK, member.getRank().name())
                        .set(CLAN_MEMBERS.REALM, Core.getCurrentRealm().getId())
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan member {} for clan {}", member.getUuid(), clan.getId(), ex).submit();
                    return null;
                });
    }

    public void deleteClanMember(Clan clan, ClanMember member) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.deleteFrom(CLAN_MEMBERS)
                        .where(CLAN_MEMBERS.CLAN.eq(clan.getId()))
                        .and(CLAN_MEMBERS.MEMBER.eq(member.getUuid().toString()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to delete clan member {} for clan {}", member.getUuid(), clan.getId(), ex).submit();
                    return null;
                });
    }

    public List<ClanMember> getMembers(Clan clan) {
        try {
            return getMembers(clan.getId());
        } catch (Exception ex) {
            log.error("Failed to load clan members for {}", clan.getId(), ex).submit();
            return new ArrayList<>();
        }
    }

    /** Reads a clan's members, failing rather than answering empty when the read fails. */
    public List<ClanMember> getMembers(long clanId) {
        return getMembers(List.of(clanId)).getOrDefault(clanId, new ArrayList<>());
    }

    /** Reads the members of the clans that have any, by clan, failing rather than answering empty when the read fails. */
    public Map<Long, List<ClanMember>> getMembers(Collection<Long> clanIds) {
        final Map<Long, List<ClanMember>> members = new HashMap<>();
        // Named columns, since clan_members has a realm column the generated table doesn't, and a * would shift the
        // columns read after it
        var records = database.getDslContext()
                .select(CLAN_MEMBERS.CLAN, CLAN_MEMBERS.RANK, CLIENTS.NAME, CLIENTS.UUID)
                .from(CLAN_MEMBERS)
                .innerJoin(CLIENTS)
                .on(CLIENTS.UUID.eq(CLAN_MEMBERS.MEMBER))
                .where(CLAN_MEMBERS.CLAN.in(clanIds))
                .fetch();

        for (var memberRecord : records) {
            members.computeIfAbsent(memberRecord.get(CLAN_MEMBERS.CLAN), id -> new ArrayList<>())
                    .add(member(memberRecord));
        }
        return members;
    }

    /** The members of every clan in {@code realm}, keyed by clan, read in one query. */
    public Map<Long, List<ClanMember>> getMembersInRealm(int realm) {
        final Map<Long, List<ClanMember>> members = new HashMap<>();
        try {
            database.getDslContext()
                    .select(CLAN_MEMBERS.CLAN, CLAN_MEMBERS.RANK, CLIENTS.NAME, CLIENTS.UUID)
                    .from(CLAN_MEMBERS)
                    .innerJoin(CLIENTS)
                    .on(CLIENTS.UUID.eq(CLAN_MEMBERS.MEMBER))
                    .where(CLAN_MEMBERS.CLAN.in(ClanRepository.inRealm(realm)))
                    .orderBy(CLAN_MEMBERS.ID)
                    .fetch()
                    .forEach(row -> members.computeIfAbsent(row.get(CLAN_MEMBERS.CLAN), clan -> new ArrayList<>())
                            .add(member(row)));
        } catch (Exception ex) {
            log.error("Failed to load the clan members of realm {}", realm, ex).submit();
        }
        return members;
    }

    private static ClanMember member(org.jooq.Record row) {
        return new ClanMember(UUID.fromString(row.get(CLIENTS.UUID)),
                ClanMember.MemberRank.valueOf(row.get(CLAN_MEMBERS.RANK)), row.get(CLIENTS.NAME));
    }

    public void updateClanMemberRank(Clan clan, ClanMember member) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
                    ctx.update(CLAN_MEMBERS)
                            .set(CLAN_MEMBERS.RANK, member.getRank().name())
                            .where(CLAN_MEMBERS.CLAN.eq(clan.getId()))
                            .and(CLAN_MEMBERS.MEMBER.eq(member.getUuid().toString()))
                            .execute();
                })
                .exceptionally(ex -> {
                    log.error("Failed to update clan member rank for {} in clan {}", member.getUuid(), clan.getId(), ex).submit();
                    return null;
                });
    }
}
