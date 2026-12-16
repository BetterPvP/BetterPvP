package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.writer.CampGrant;
import me.mykindos.betterpvp.clans.database.jooq.tables.records.ClanMetadataRecord;
import me.mykindos.betterpvp.clans.database.jooq.tables.records.ClansRecord;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.database.repository.IRepository;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.utilities.model.item.banner.BannerColor;
import me.mykindos.betterpvp.core.utilities.model.item.banner.BannerWrapper;
import org.bukkit.Location;
import org.bukkit.block.banner.Pattern;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BannerMeta;
import org.jetbrains.annotations.Nullable;
import org.jooq.BatchBindStep;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Record2;
import org.jooq.Result;
import org.jooq.Select;
import org.jooq.Table;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLANS;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_METADATA;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_PROPERTIES;

@CustomLog
@Singleton
public class ClanRepository implements IRepository<Clan> {

    private final Database database;
    private final PropertyMapper propertyMapper;
    private final ClanMemberStore members;

    /** Property values waiting for the next batch, by clan and property. */
    private final ConcurrentHashMap<QueuedProperty, String> queuedPropertyUpdates;

    @Inject
    ClanRepository(Database database, PropertyMapper propertyMapper, ClanMemberStore members) {
        this.database = database;
        this.propertyMapper = propertyMapper;
        this.members = members;
        this.queuedPropertyUpdates = new ConcurrentHashMap<>();
    }

    @Override
    public List<Clan> getAll() {
        return build(readAll(Core.getCurrentRealm().getId()));
    }

    /** A realm's clan rows, with their metadata and properties keyed by clan id. */
    public record StoredClans(List<ClansRecord> clans, Map<Long, ClanMetadataRecord> metadata,
                              Map<Long, Result<Record2<String, String>>> properties) {
    }

    /** Reads a realm's clans, metadata and properties in three queries, however many clans it has. */
    public StoredClans readAll(int realm) {
        final DSLContext ctx = database.getDslContext();
        final List<ClansRecord> clans = orEmpty(() -> ctx.selectFrom(CLANS).where(CLANS.REALM.eq(realm)).fetch(),
                List.of(), "clans");
        final Map<Long, ClanMetadataRecord> metadata = orEmpty(() -> ctx.selectFrom(CLAN_METADATA)
                .where(CLAN_METADATA.CLAN.in(inRealm(realm)))
                .fetchMap(CLAN_METADATA.CLAN), Map.of(), "clan metadata");
        final Map<Long, Result<Record2<String, String>>> properties = orEmpty(() -> {
            final Map<Long, Result<Record2<String, String>>> grouped = new HashMap<>();
            ctx.select(CLAN_PROPERTIES.CLAN, CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE)
                    .from(CLAN_PROPERTIES)
                    .where(CLAN_PROPERTIES.CLAN.in(inRealm(realm)))
                    .fetch()
                    .intoGroups(CLAN_PROPERTIES.CLAN)
                    .forEach((clan, rows) -> grouped.put(clan, rows.into(CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE)));
            return grouped;
        }, Map.of(), "clan properties");
        return new StoredClans(clans, metadata, properties);
    }

    /** The ids of a realm's clans, for reading their other rows in one query. */
    public static Select<Record1<Long>> inRealm(int realm) {
        return DSL.select(CLANS.ID).from(CLANS).where(CLANS.REALM.eq(realm));
    }

    /** Builds the clans {@link #readAll} read. On the main thread, since vaults, mailboxes and banners hold items. */
    public List<Clan> build(StoredClans stored) {
        final List<Clan> clans = new ArrayList<>();
        for (ClansRecord clanRecord : stored.clans()) {
            final long id = clanRecord.getId();
            try {
                clans.add(load(clanRecord, stored.metadata().get(id), stored.properties().getOrDefault(id, noProperties())));
            } catch (Exception ex) {
                log.error("Failed to load clan {}", id, ex).submit();
            }
        }
        return clans;
    }

    /** Reads one clan's own row, metadata and properties. Members, relations and territory are read separately. */
    public Optional<Clan> getById(long clanId) {
        try {
            return Optional.ofNullable(database.getDslContext()
                    .selectFrom(CLANS)
                    .where(CLANS.ID.eq(clanId))
                    .fetchOne())
                    .map(clanRecord -> load(clanRecord,
                            orEmpty(() -> getMetadata(clanId), null, "clan metadata for " + clanId),
                            orEmpty(() -> database.getDslContext()
                                            .select(CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE)
                                            .from(CLAN_PROPERTIES)
                                            .where(CLAN_PROPERTIES.CLAN.eq(clanId))
                                            .fetch(),
                                    noProperties(), "clan properties for " + clanId)));
        } catch (Exception ex) {
            log.error("Failed to load clan {}", clanId, ex).submit();
            return Optional.empty();
        }
    }

    private Result<Record2<String, String>> noProperties() {
        return database.getDslContext().newResult(CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE);
    }

    /** Runs a read on the database's threads, off the main thread. */
    public <T> CompletableFuture<T> readAsync(Supplier<T> read) {
        return database.getAsyncDslContext().executeAsync(ignored -> read.get());
    }

    /** A read that logs its failure and answers {@code empty}, so the clans still load without that part. */
    private static <T> T orEmpty(Supplier<T> read, T empty, String what) {
        try {
            return read.get();
        } catch (DataAccessException ex) {
            log.error("Failed to load {}", what, ex).submit();
            return empty;
        }
    }

    /** Reads just a clan's name, or empty when the clan no longer exists. */
    public Optional<String> getName(long clanId) {
        return Optional.ofNullable(getNames(List.of(clanId)).get(clanId));
    }

    /** The names of the clans that still exist, by id. */
    public Map<Long, String> getNames(Collection<Long> clanIds) {
        return database.getDslContext()
                .select(CLANS.ID, CLANS.NAME)
                .from(CLANS)
                .where(CLANS.ID.in(clanIds))
                .fetchMap(CLANS.ID, CLANS.NAME);
    }

    /** The ids of every clan in this server's realm. */
    public List<Long> getIds() {
        return database.getDslContext()
                .select(CLANS.ID)
                .from(CLANS)
                .where(CLANS.REALM.eq(Core.getCurrentRealm().getId()))
                .fetch(CLANS.ID);
    }

    /** The number of the last change the Clans service applied, or 0 before its first. */
    public long getChangeSequence() {
        final Long sequence = database.getDslContext()
                .fetchOptional("SELECT sequence FROM clan_change_sequence WHERE id = 1")
                .map(row -> row.get(0, Long.class))
                .orElse(null);
        return sequence == null ? 0 : sequence;
    }

    private Clan load(ClansRecord clanRecord, @Nullable ClanMetadataRecord metadata,
                      Result<Record2<String, String>> properties) {
        String coreLocString = clanRecord.get(CLANS.HOME);
        Location coreLoc = coreLocString == null || coreLocString.isEmpty() ? null : UtilWorld.stringToLocation(coreLocString);

        Clan clan = new Clan(clanRecord.get(CLANS.ID));
        clan.setName(clanRecord.get(CLANS.NAME));
        clan.getCore().setPosition(coreLoc);

        if (metadata != null) {
            readMetadata(clan, metadata);
        }
        propertyMapper.parseProperties(properties, clan);
        clan.getProperties().registerListener(clan);
        return clan;
    }

    private static void readMetadata(Clan clan, ClanMetadataRecord metadata) {
        String banner = metadata.getBanner();
        String vault = metadata.getVault();
        String mailbox = metadata.getMailbox();

        if (vault != null) {
            clan.getCore().getVault().read(vault);
        }

        if (mailbox != null) {
            clan.getCore().getMailbox().read(mailbox);
        }

        if (banner != null && !banner.isEmpty()) {
            readBanner(clan, banner);
        }
    }

    /** Sets the clan's banner from its stored form, as {@link #encodeBanner} writes it. */
    public static void readBanner(Clan clan, String banner) {
        final ItemStack bannerItem = ItemStack.deserializeBytes(Base64.getDecoder().decode(banner));
        final BannerMeta bannerMeta = (BannerMeta) bannerItem.getItemMeta();
        final BannerColor color = BannerColor.fromType(bannerItem.getType());
        final List<Pattern> patterns = bannerMeta.getPatterns();
        clan.setBanner(BannerWrapper.builder().baseColor(color).patterns(patterns).build());
    }

    public static String encodeBanner(Clan clan) {
        return Base64.getEncoder().encodeToString(clan.getBanner().get().serializeAsBytes());
    }

    /** The core position as the clans table stores it, empty when the clan has no core. */
    public static String encodeHome(Clan clan) {
        final Location position = clan.getCore().getPosition();
        return position == null ? "" : UtilWorld.locationToString(position, false);
    }

    /** Reads a clan's stored banner, vault and mailbox, or null when the clan has none. */
    public @Nullable ClanMetadataRecord getMetadata(long clanId) {
        return database.getDslContext().selectFrom(CLAN_METADATA)
                .where(CLAN_METADATA.CLAN.eq(clanId))
                .fetchOne();
    }

    /** Reads a clan's stored core position, empty when it has none. */
    public String getHome(long clanId) {
        return getHomes(List.of(clanId)).getOrDefault(clanId, "");
    }

    /** The stored core positions of the clans, by id, empty for a clan without one. */
    public Map<Long, String> getHomes(Collection<Long> clanIds) {
        final Map<Long, String> homes = new HashMap<>();
        database.getDslContext().select(CLANS.ID, CLANS.HOME)
                .from(CLANS)
                .where(CLANS.ID.in(clanIds))
                .forEach(row -> homes.put(row.value1(), row.value2() == null ? "" : row.value2()));
        return homes;
    }

    /** The stored banners of the clans, by id, without reading their vaults and mailboxes. */
    public Map<Long, String> getBanners(Collection<Long> clanIds) {
        return database.getDslContext().select(CLAN_METADATA.CLAN, CLAN_METADATA.BANNER)
                .from(CLAN_METADATA)
                .where(CLAN_METADATA.CLAN.in(clanIds))
                .fetchMap(CLAN_METADATA.CLAN, CLAN_METADATA.BANNER);
    }

    /** Reads a clan's stored properties, leaving out its balance, which the ledger keeps. */
    public Result<Record2<String, String>> getProperties(long clanId) {
        return getProperties(List.of(clanId)).getOrDefault(clanId,
                database.getDslContext().newResult(CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE));
    }

    /** The stored properties of the clans that have any, by id, leaving out balances, which the ledger keeps. */
    public Map<Long, Result<Record2<String, String>>> getProperties(Collection<Long> clanIds) {
        final DSLContext context = database.getDslContext();
        final Map<Long, Result<Record2<String, String>>> properties = new HashMap<>();
        context.select(CLAN_PROPERTIES.CLAN, CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE)
                .from(CLAN_PROPERTIES)
                .where(CLAN_PROPERTIES.CLAN.in(clanIds))
                .and(CLAN_PROPERTIES.PROPERTY.ne(ClanProperty.BALANCE.name()))
                .forEach(row -> properties.computeIfAbsent(row.value1(),
                                id -> context.newResult(CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE))
                        .add(context.newRecord(CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE)
                                .values(row.value2(), row.value3())));
        return properties;
    }

    /** Puts stored properties into the clan without writing them back. */
    public void readProperties(Clan clan, Result<Record2<String, String>> properties) {
        propertyMapper.parseProperties(properties, clan);
    }

    private record QueuedProperty(long clan, String property) {
    }

    public void saveProperty(Clan clan, String property, Object value) {
        queuedPropertyUpdates.put(new QueuedProperty(clan.getId(), property), value.toString());
    }

    /** Upserts every queued value in one bound batch, which the driver sends as multi-row inserts. */
    public void processPropertyUpdates(boolean async) {
        final Map<QueuedProperty, String> taken = new HashMap<>(queuedPropertyUpdates);
        // A value queued again since the copy is newer, so it stays for the next batch
        taken.forEach(queuedPropertyUpdates::remove);
        if (taken.isEmpty()) {
            return;
        }

        final Consumer<DSLContext> write = ctx -> {
            final BatchBindStep batch = ctx.batch(ctx.insertInto(CLAN_PROPERTIES, CLAN_PROPERTIES.CLAN,
                            CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE)
                    .values((Long) null, null, null)
                    .onConflict(CLAN_PROPERTIES.CLAN, CLAN_PROPERTIES.PROPERTY)
                    .doUpdate()
                    .set(CLAN_PROPERTIES.VALUE, DSL.excluded(CLAN_PROPERTIES.VALUE)));
            taken.forEach((key, value) -> batch.bind(key.clan(), key.property(), value));
            batch.execute();
        };
        if (async) {
            database.getAsyncDslContext().executeAsyncVoid(write)
                    .exceptionally(ex -> {
                        log.error("Failed to process clan property updates", ex).submit();
                        return null;
                    });
        } else {
            write.accept(database.getDslContext());
        }

        log.info("Updated clan properties with {} rows", taken.size()).submit();
    }

    @Override
    public void save(Clan clan) {

        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            ctx.insertInto(CLANS)
                    .set(CLANS.ID, clan.getId())
                    .set(CLANS.REALM, Core.getCurrentRealm().getId())
                    .set(CLANS.NAME, clan.getName())
                    .execute();

            ctx.insertInto(CLAN_METADATA)
                    .set(CLAN_METADATA.CLAN, clan.getId())
                    .set(CLAN_METADATA.BANNER, "")
                    .set(CLAN_METADATA.VAULT, "")
                    .set(CLAN_METADATA.MAILBOX, "")
                    .execute();

            for (var member : clan.getMembers()) {
                members.saveClanMember(clan, member);
            }

        }).exceptionally(ex -> {
            log.error("Failed to save clan {}", clan.getName(), ex).submit();
            return null;
        });

    }

    public void delete(Clan clan) {
        forgetQueuedProperties(clan);

        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.deleteFrom(CLANS)
                        .where(CLANS.ID.eq(clan.getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to delete clan {}", clan.getName(), ex).submit();
                    return null;
                });
        // The other tables cascade deletes
    }

    /** Drops property writes still waiting for a clan that is gone, so the next batch does not fail on it. */
    public void forgetQueuedProperties(Clan clan) {
        queuedPropertyUpdates.keySet().removeIf(key -> key.clan() == clan.getId());
    }

    public void updateClanCore(Clan clan) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
                    ctx.update(CLANS).set(CLANS.HOME, encodeHome(clan))
                            .where(CLANS.ID.eq(clan.getId()))
                            .execute();
                })
                .exceptionally(ex -> {
                    log.error("Failed to update clan core for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public void updateClanName(Clan clan) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.update(CLANS)
                        .set(CLANS.NAME, clan.getName())
                        .where(CLANS.ID.eq(clan.getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to update clan name for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public void updateClanBanner(Clan clan) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.update(CLAN_METADATA)
                        .set(CLAN_METADATA.BANNER, encodeBanner(clan))
                        .where(CLAN_METADATA.CLAN.eq(clan.getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to update clan banner for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public void updateClanVault(Clan clan) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
                    ctx.update(CLAN_METADATA)
                            .set(CLAN_METADATA.VAULT, clan.getCore().getVault().serialize())
                            .where(CLAN_METADATA.CLAN.eq(clan.getId()))
                            .execute();

                }).exceptionally(ex -> {
                    log.error("Failed to update clan vault for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public CompletableFuture<Void> updateClanMailbox(Clan clan) {
        return database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.update(CLAN_METADATA)
                        .set(CLAN_METADATA.MAILBOX, clan.getCore().getMailbox().serialize())
                        .where(CLAN_METADATA.CLAN.eq(clan.getId()))
                        .execute())
                .whenComplete((unused, ex) -> {
                    if (ex != null) {
                        log.error("Failed to update clan mailbox for clan: {}", clan.getName(), ex).submit();
                    }
                });
    }

    /** The camp permissions the Clans service has recorded for a clan. */
    public List<CampGrant> getCampGrants(long clanId) {
        return getCampGrants(List.of(clanId)).getOrDefault(clanId, List.of());
    }

    /** The camp permissions the Clans service has recorded for the clans that have any, by id. */
    public Map<Long, List<CampGrant>> getCampGrants(Collection<Long> clanIds) {
        final Field<Long> clan = DSL.field(DSL.name("clan"), Long.class);
        final Table<?> table = DSL.table(DSL.name("clan_camp_permissions"));
        final Field<String> scope = DSL.field(DSL.name("scope"), String.class);
        final Field<String> rank = DSL.field(DSL.name("rank"), String.class);
        final Field<String> action = DSL.field(DSL.name("action"), String.class);
        final Field<Boolean> allowed = DSL.field(DSL.name("allowed"), Boolean.class);

        final Map<Long, List<CampGrant>> grants = new HashMap<>();
        database.getDslContext()
                .select(clan, scope, rank, action, allowed)
                .from(table)
                .where(clan.in(clanIds))
                .forEach(row -> grants.computeIfAbsent(row.value1(), id -> new ArrayList<>())
                        .add(new CampGrant(CampGrant.Scope.valueOf(row.value2()),
                                row.value3().isEmpty() ? null : ClanMember.MemberRank.valueOf(row.value3()),
                                row.value4().isEmpty() ? null : row.value4(),
                                row.value5())));
        return grants;
    }
}
