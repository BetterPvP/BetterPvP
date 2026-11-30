package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.insurance.Insurance;
import me.mykindos.betterpvp.clans.clans.insurance.InsuranceType;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.pillage.StoredPillage;
import me.mykindos.betterpvp.clans.clans.writer.CampGrant;
import me.mykindos.betterpvp.clans.database.jooq.tables.records.ClanMetadataRecord;
import me.mykindos.betterpvp.clans.database.jooq.tables.records.ClansRecord;
import me.mykindos.betterpvp.clans.database.jooq.tables.records.GetClanKillLogsRecord;
import me.mykindos.betterpvp.clans.logging.KillClanLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.database.repository.IRepository;
import me.mykindos.betterpvp.core.logging.CachedLog;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.utilities.model.item.banner.BannerColor;
import me.mykindos.betterpvp.core.utilities.model.item.banner.BannerWrapper;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.banner.Pattern;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BannerMeta;
import org.jetbrains.annotations.Nullable;
import org.jooq.Field;
import org.jooq.Query;
import org.jooq.Record2;
import org.jooq.Result;
import org.jooq.Table;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLANS;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLANS_DOMINANCE_SCALE;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLANS_KILLS;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_ALLIANCES;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_ENEMIES;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_INSURANCE;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_MEMBERS;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_METADATA;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_PROPERTIES;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_TERRITORY;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.GET_CLAN_KILL_LOGS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;

@CustomLog
@Singleton
public class ClanRepository implements IRepository<Clan> {

    /** Territory and member rows carry their clan's realm, which the realm-wide unique indexes need. */
    private static final Field<Integer> REALM = DSL.field(DSL.name("realm"), Integer.class);

    private final Database database;
    private final PropertyMapper propertyMapper;
    private final LogRepository logRepository;

    private final ConcurrentHashMap<String, Query> queuedPropertyUpdates;

    @Inject
    ClanRepository(Database database, PropertyMapper propertyMapper, LogRepository logRepository) {
        this.database = database;
        this.propertyMapper = propertyMapper;
        this.logRepository = logRepository;
        this.queuedPropertyUpdates = new ConcurrentHashMap<>();
    }

    @Override
    public List<Clan> getAll() {
        List<Clan> clanList = new ArrayList<>();

        try {
            var records = database.getDslContext()
                    .selectFrom(CLANS)
                    .where(CLANS.REALM.eq(Core.getCurrentRealm().getId()))
                    .fetch();

            for (var clanRecord : records) {
                clanList.add(load(clanRecord));
            }
        } catch (Exception ex) {
            log.error("Failed to load clans", ex).submit();
        }


        return clanList;
    }

    /** Reads one clan's own row, metadata and properties. Members, relations and territory are read separately. */
    public Optional<Clan> getById(long clanId) {
        try {
            return Optional.ofNullable(database.getDslContext()
                    .selectFrom(CLANS)
                    .where(CLANS.ID.eq(clanId))
                    .fetchOne())
                    .map(this::load);
        } catch (Exception ex) {
            log.error("Failed to load clan {}", clanId, ex).submit();
            return Optional.empty();
        }
    }

    /** Reads just a clan's name, or empty when the clan no longer exists. */
    public Optional<String> getName(long clanId) {
        return Optional.ofNullable(database.getDslContext()
                .select(CLANS.NAME)
                .from(CLANS)
                .where(CLANS.ID.eq(clanId))
                .fetchOne(CLANS.NAME));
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

    private Clan load(ClansRecord clanRecord) {
        String coreLocString = clanRecord.get(CLANS.HOME);
        Location coreLoc = coreLocString == null || coreLocString.isEmpty() ? null : UtilWorld.stringToLocation(coreLocString);

        Clan clan = new Clan(clanRecord.get(CLANS.ID));
        clan.setName(clanRecord.get(CLANS.NAME));
        clan.getCore().setPosition(coreLoc);

        loadMetadata(clan);
        loadProperties(clan);
        return clan;
    }

    private void loadMetadata(Clan clan) {
        try {
            ClanMetadataRecord result = database.getDslContext().selectFrom(CLAN_METADATA)
                    .where(CLAN_METADATA.CLAN.eq(clan.getId()))
                    .fetchOne();

            if (result == null) return;

            String banner = result.getBanner();
            String vault = result.getVault();
            String mailbox = result.getMailbox();

            if (vault != null) {
                clan.getCore().getVault().read(vault);
            }

            if (mailbox != null) {
                clan.getCore().getMailbox().read(mailbox);
            }

            if (banner != null && !banner.isEmpty()) {
                readBanner(clan, banner);
            }
        } catch (DataAccessException ex) {
            log.error("Failed to load clan metadata for {}", clan.getId(), ex).submit();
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
        final String home = database.getDslContext().select(CLANS.HOME)
                .from(CLANS)
                .where(CLANS.ID.eq(clanId))
                .fetchOne(CLANS.HOME);
        return home == null ? "" : home;
    }

    /** Reads a clan's stored properties, leaving out its balance, which the ledger keeps. */
    public Result<Record2<String, String>> getProperties(long clanId) {
        return database.getDslContext()
                .select(CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE)
                .from(CLAN_PROPERTIES)
                .where(CLAN_PROPERTIES.CLAN.eq(clanId))
                .and(CLAN_PROPERTIES.PROPERTY.ne(ClanProperty.BALANCE.name()))
                .fetch();
    }

    /** Puts stored properties into the clan without writing them back. */
    public void readProperties(Clan clan, Result<Record2<String, String>> properties) {
        propertyMapper.parseProperties(properties, clan);
    }

    public List<String> getTerritoryChunks(long clanId) {
        return database.getDslContext()
                .select(CLAN_TERRITORY.CHUNK)
                .from(CLAN_TERRITORY)
                .where(CLAN_TERRITORY.CLAN.eq(clanId))
                .fetch(CLAN_TERRITORY.CHUNK);
    }

    private void loadProperties(Clan clan) {

        try {
            Result<Record2<String, String>> result = database.getDslContext()
                    .select(CLAN_PROPERTIES.PROPERTY, CLAN_PROPERTIES.VALUE)
                    .from(CLAN_PROPERTIES)
                    .where(CLAN_PROPERTIES.CLAN.eq(clan.getId()))
                    .fetch();

            propertyMapper.parseProperties(result, clan);

        } catch (DataAccessException ex) {
            log.error("Failed to load clan properties for {}", clan.getId(), ex).submit();
        }

        clan.getProperties().registerListener(clan);
    }

    public void saveProperty(Clan clan, String property, Object value) {
        Query query = database.getDslContext()
                .insertInto(CLAN_PROPERTIES)
                .set(CLAN_PROPERTIES.CLAN, clan.getId())
                .set(CLAN_PROPERTIES.PROPERTY, property)
                .set(CLAN_PROPERTIES.VALUE, value.toString())
                .onDuplicateKeyUpdate()
                .set(CLAN_PROPERTIES.VALUE, value.toString());

        queuedPropertyUpdates.put(clan.getId() + property, query);
    }

    public void processPropertyUpdates(boolean async) {
        ConcurrentHashMap<String, Query> statements = new ConcurrentHashMap<>(queuedPropertyUpdates);
        queuedPropertyUpdates.clear();

        List<Query> statementList = statements.values().stream().toList();
        if (async) {
            database.getAsyncDslContext().executeAsyncVoid(ctx -> ctx.batch(statementList).execute())
                    .exceptionally(ex -> {
                        log.error("Failed to process clan property updates", ex).submit();
                        return null;
                    });
        } else {
            database.getDslContext().batch(statementList).execute();
        }

        log.info("Updated clan properties with {} queries", statements.size()).submit();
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
                saveClanMember(clan, member);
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
        queuedPropertyUpdates.entrySet().removeIf(entry -> entry.getKey().startsWith(String.valueOf(clan.getId())));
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
                .exceptionally(ex -> {
                    log.error("Failed to update clan mailbox for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    //region Clan territory
    public void saveClanTerritory(IClan clan, String chunk) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_TERRITORY)
                        .set(CLAN_TERRITORY.CLAN, clan.getId())
                        .set(CLAN_TERRITORY.CHUNK, chunk)
                        .set(REALM, Core.getCurrentRealm().getId())
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan territory for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public void deleteClanTerritory(IClan clan, String chunk) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.deleteFrom(CLAN_TERRITORY)
                        .where(CLAN_TERRITORY.CLAN.eq(clan.getId()))
                        .and(CLAN_TERRITORY.CHUNK.eq(chunk))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to delete clan territory for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public List<ClanTerritory> getTerritory(Clan clan) {
        List<ClanTerritory> territory = new ArrayList<>();

        try {
            var records = database.getDslContext()
                    .selectFrom(CLAN_TERRITORY)
                    .where(CLAN_TERRITORY.CLAN.eq(clan.getId()))
                    .fetch();

            for (var territoryRecord : records) {
                String chunk = territoryRecord.get(CLAN_TERRITORY.CHUNK);
                territory.add(new ClanTerritory(chunk));
            }
        } catch (Exception ex) {
            log.error("Failed to load clan territory for {}", clan.getId(), ex).submit();
        }

        return territory;
    }
//endregion

    //region Clan members
    public void saveClanMember(Clan clan, ClanMember member) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_MEMBERS)
                        .set(CLAN_MEMBERS.CLAN, clan.getId())
                        .set(CLAN_MEMBERS.MEMBER, member.getUuid().toString())
                        .set(CLAN_MEMBERS.RANK, member.getRank().name())
                        .set(REALM, Core.getCurrentRealm().getId())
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
        List<ClanMember> members = new ArrayList<>();
        // Named columns, since clan_members has a realm column the generated table doesn't, and a * would shift the
        // columns read after it
        var records = database.getDslContext()
                .select(CLAN_MEMBERS.RANK, CLIENTS.NAME, CLIENTS.UUID)
                .from(CLAN_MEMBERS)
                .innerJoin(CLIENTS)
                .on(CLIENTS.UUID.eq(CLAN_MEMBERS.MEMBER))
                .where(CLAN_MEMBERS.CLAN.eq(clanId))
                .fetch();

        for (var memberRecord : records) {
            String uuid = memberRecord.get(CLIENTS.UUID);
            ClanMember.MemberRank rank = ClanMember.MemberRank.valueOf(memberRecord.get(CLAN_MEMBERS.RANK));
            String name = memberRecord.get(CLIENTS.NAME);

            members.add(new ClanMember(UUID.fromString(uuid), rank, name));
        }
        return members;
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

    //endregion

    //region Clan alliances
    public void saveClanAlliance(IClan clan, ClanAlliance alliance) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_ALLIANCES)
                        .set(CLAN_ALLIANCES.CLAN, clan.getId())
                        .set(CLAN_ALLIANCES.ALLY_CLAN, alliance.getClan().getId())
                        .set(CLAN_ALLIANCES.TRUSTED, alliance.isTrusted() ? 1 : 0)
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan alliance for {} and {}", clan.getName(), alliance.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public void deleteClanAlliance(IClan clan, ClanAlliance alliance) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.deleteFrom(CLAN_ALLIANCES)
                        .where(CLAN_ALLIANCES.CLAN.eq(clan.getId()))
                        .and(CLAN_ALLIANCES.ALLY_CLAN.eq(alliance.getClan().getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to delete clan alliance for {} and {}", clan.getName(), alliance.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public List<ClanAlliance> getAlliances(ClanManager clanManager, Clan clan) {
        List<ClanAlliance> alliances = new ArrayList<>();

        try {
            var records = database.getDslContext()
                    .selectFrom(CLAN_ALLIANCES)
                    .where(CLAN_ALLIANCES.CLAN.eq(clan.getId()))
                    .fetch();

            for (var alliancesRecord : records) {
                long allyId = alliancesRecord.get(CLAN_ALLIANCES.ALLY_CLAN);
                var otherClan = clanManager.getClanById(allyId);

                if (otherClan.isPresent()) {
                    boolean trusted = alliancesRecord.get(CLAN_ALLIANCES.TRUSTED) != 0;
                    alliances.add(new ClanAlliance(otherClan.get(), trusted));
                } else {
                    log.warn("Could not find clan with id {}", allyId).submit();
                }
            }
        } catch (Exception ex) {
            log.error("Failed to load clan alliances for {}", clan.getId(), ex).submit();
        }

        return alliances;
    }

    /** The clans {@code clanId} is allied with, mapped to whether the alliance is trusted. */
    public Map<Long, Boolean> getAllianceIds(long clanId) {
        final Map<Long, Boolean> alliances = new HashMap<>();
        database.getDslContext()
                .selectFrom(CLAN_ALLIANCES)
                .where(CLAN_ALLIANCES.CLAN.eq(clanId))
                .forEach(row -> alliances.put(row.get(CLAN_ALLIANCES.ALLY_CLAN), row.get(CLAN_ALLIANCES.TRUSTED) != 0));
        return alliances;
    }

    /** The clans {@code clanId} is an enemy of, mapped to its dominance over each. */
    public Map<Long, Integer> getEnemyIds(long clanId) {
        final Map<Long, Integer> enemies = new HashMap<>();
        database.getDslContext()
                .selectFrom(CLAN_ENEMIES)
                .where(CLAN_ENEMIES.CLAN.eq(clanId))
                .forEach(row -> enemies.put(row.get(CLAN_ENEMIES.ENEMY_CLAN), row.get(CLAN_ENEMIES.DOMINANCE)));
        return enemies;
    }

    /** The pillages that have not finished yet, by or on {@code clanId}. */
    public List<StoredPillage> getActivePillages(long clanId) {
        return readPillages("WHERE (pillager = ? OR pillaged = ?) AND finish_at > ?", clanId, clanId,
                System.currentTimeMillis());
    }

    /** Every pillage that has not finished yet. */
    public List<StoredPillage> getActivePillages() {
        return readPillages("WHERE finish_at > ?", System.currentTimeMillis());
    }

    private List<StoredPillage> readPillages(String where, Object... arguments) {
        return database.getDslContext()
                .fetch("SELECT pillager, pillaged, started_at, finish_at FROM clan_pillages " + where, arguments)
                .map(row -> new StoredPillage(row.get(0, Long.class), row.get(1, Long.class), row.get(2, Long.class),
                        row.get(3, Long.class)));
    }

    /** Records a pillage for a network of one server, where nothing else writes clans. */
    public void savePillage(Pillage pillage) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.execute("""
                                INSERT INTO clan_pillages (pillager, pillaged, started_at, finish_at) VALUES (?, ?, ?, ?)
                                ON CONFLICT (pillager, pillaged) DO UPDATE
                                SET started_at = EXCLUDED.started_at, finish_at = EXCLUDED.finish_at""",
                        pillage.getPillager().getId(), pillage.getPillaged().getId(), pillage.getPillageStartTime(),
                        pillage.getPillageFinishTime()))
                .exceptionally(ex -> {
                    log.error("Failed to save the pillage of {} by {}", pillage.getPillaged().getName(),
                            pillage.getPillager().getName(), ex).submit();
                    return null;
                });
    }

    public void saveTrust(IClan clan, ClanAlliance alliance) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.update(CLAN_ALLIANCES)
                        .set(CLAN_ALLIANCES.TRUSTED, alliance.isTrusted() ? 1 : 0)
                        .where(CLAN_ALLIANCES.CLAN.eq(clan.getId()))
                        .and(CLAN_ALLIANCES.ALLY_CLAN.eq(alliance.getClan().getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan alliance trust for {} and {}", clan.getName(), alliance.getClan().getName(), ex).submit();
                    return null;
                });
    }
    //endregion

    //region Clan enemies
    public void saveClanEnemy(IClan clan, ClanEnemy enemy) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_ENEMIES)
                        .set(CLAN_ENEMIES.CLAN, clan.getId())
                        .set(CLAN_ENEMIES.ENEMY_CLAN, enemy.getClan().getId())
                        .set(CLAN_ENEMIES.DOMINANCE, (int) enemy.getDominance())
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan enemy for {} and {}", clan.getName(), enemy.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public void deleteClanEnemy(IClan clan, ClanEnemy enemy) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.deleteFrom(CLAN_ENEMIES)
                        .where(CLAN_ENEMIES.CLAN.eq(clan.getId()))
                        .and(CLAN_ENEMIES.ENEMY_CLAN.eq(enemy.getClan().getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to delete clan enemy for {} and {}", clan.getName(), enemy.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public void updateDominance(IClan clan, ClanEnemy enemy) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.update(CLAN_ENEMIES)
                        .set(CLAN_ENEMIES.DOMINANCE, (int) enemy.getDominance())
                        .where(CLAN_ENEMIES.CLAN.eq(clan.getId()))
                        .and(CLAN_ENEMIES.ENEMY_CLAN.eq(enemy.getClan().getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to update clan enemy dominance for {} and {}", clan.getName(), enemy.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public List<ClanEnemy> getEnemies(ClanManager clanManager, Clan clan) {
        List<ClanEnemy> enemies = new ArrayList<>();

        try {
            var records = database.getDslContext()
                    .selectFrom(CLAN_ENEMIES)
                    .where(CLAN_ENEMIES.CLAN.eq(clan.getId()))
                    .fetch();

            for (var enemiesRecord : records) {
                long enemyId = enemiesRecord.get(CLAN_ENEMIES.ENEMY_CLAN);
                var otherClan = clanManager.getClanById(enemyId);

                if (otherClan.isPresent()) {
                    int dominance = enemiesRecord.get(CLAN_ENEMIES.DOMINANCE);
                    enemies.add(new ClanEnemy(otherClan.get(), dominance));
                }
            }
        } catch (Exception ex) {
            log.error("Failed to load clan enemies for {}", clan.getId(), ex).submit();
        }

        return enemies;
    }
//endregion

    /** The camp permissions the Clans service has recorded for a clan. */
    public List<CampGrant> getCampGrants(long clanId) {
        final Table<?> table = DSL.table(DSL.name("clan_camp_permissions"));
        final Field<String> scope = DSL.field(DSL.name("scope"), String.class);
        final Field<String> rank = DSL.field(DSL.name("rank"), String.class);
        final Field<String> action = DSL.field(DSL.name("action"), String.class);
        final Field<Boolean> allowed = DSL.field(DSL.name("allowed"), Boolean.class);

        return database.getDslContext()
                .select(scope, rank, action, allowed)
                .from(table)
                .where(DSL.field(DSL.name("clan"), Long.class).eq(clanId))
                .fetch(row -> new CampGrant(CampGrant.Scope.valueOf(row.value1()),
                        row.value2().isEmpty() ? null : ClanMember.MemberRank.valueOf(row.value2()),
                        row.value3().isEmpty() ? null : row.value3(),
                        row.value4()));
    }

    public Map<Integer, Double> getDominanceScale() {
        HashMap<Integer, Double> dominanceScale = new HashMap<>();

        try {
            database.getDslContext()
                    .selectFrom(CLANS_DOMINANCE_SCALE)
                    .fetch()
                    .forEach(dominanceScaleRecord -> dominanceScale.put(
                            dominanceScaleRecord.get(CLANS_DOMINANCE_SCALE.CLAN_SIZE),
                            dominanceScaleRecord.get(CLANS_DOMINANCE_SCALE.DOMINANCE)
                    ));
        } catch (Exception ex) {
            log.error("Failed to load dominance scale", ex).submit();
        }

        return dominanceScale;
    }

    //region Insurance
    public void deleteExpiredInsurance(long duration) {
        long currentTime = System.currentTimeMillis();

        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            ctx.deleteFrom(CLAN_INSURANCE)
                    .where(CLAN_INSURANCE.TIME.le(currentTime - duration))
                    .execute();
        }).exceptionally(ex -> {
            log.error("Failed to delete expired insurance", ex).submit();
            return null;
        });
    }

    public void deleteInsuranceForClan(Clan clan) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            ctx.deleteFrom(CLAN_INSURANCE)
                    .where(CLAN_INSURANCE.CLAN.eq(clan.getId()))
                    .execute();
        }).exceptionally(ex -> {
            log.error("Failed to delete insurance for clan {}", clan.getName(), ex).submit();
            return null;
        });
    }

    public void saveInsurance(Clan clan, Insurance insurance) {
        Location location = insurance.getBlockLocation();

        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_INSURANCE)
                        .set(CLAN_INSURANCE.CLAN, clan.getId())
                        .set(CLAN_INSURANCE.INSURANCE_TYPE, insurance.getInsuranceType().name())
                        .set(CLAN_INSURANCE.MATERIAL, insurance.getBlockMaterial().name())
                        .set(CLAN_INSURANCE.DATA, insurance.getBlockData())
                        .set(CLAN_INSURANCE.TIME, insurance.getTime())
                        .set(CLAN_INSURANCE.X, location.getBlockX())
                        .set(CLAN_INSURANCE.Y, location.getBlockY())
                        .set(CLAN_INSURANCE.Z, location.getBlockZ())
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save insurance for clan {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public List<Insurance> getInsurance(Clan clan) {
        World world = Bukkit.getWorld(BPvPWorld.MAIN_WORLD_NAME);
        List<Insurance> insurance = Collections.synchronizedList(new ArrayList<>());

        try {
            database.getDslContext()
                    .selectFrom(CLAN_INSURANCE)
                    .where(CLAN_INSURANCE.CLAN.eq(clan.getId()))
                    .orderBy(CLAN_INSURANCE.TIME.asc())
                    .fetch()
                    .forEach(insuranceRecord -> {
                        InsuranceType insuranceType = InsuranceType.valueOf(insuranceRecord.get(CLAN_INSURANCE.INSURANCE_TYPE));
                        Material material = Material.valueOf(insuranceRecord.get(CLAN_INSURANCE.MATERIAL));
                        String blockData = insuranceRecord.get(CLAN_INSURANCE.DATA);
                        long time = insuranceRecord.get(CLAN_INSURANCE.TIME);
                        int blockX = insuranceRecord.get(CLAN_INSURANCE.X);
                        int blockY = insuranceRecord.get(CLAN_INSURANCE.Y);
                        int blockZ = insuranceRecord.get(CLAN_INSURANCE.Z);

                        Location blockLocation = new Location(world, blockX, blockY, blockZ);
                        insurance.add(new Insurance(time, material, blockData, insuranceType, blockLocation));
                    });
        } catch (Exception ex) {
            log.error("Failed to load insurance for {}", clan.getId(), ex).submit();
        }

        return insurance;
    }
//endregion

    public CompletableFuture<List<UUID>> getPlayersByClan(long clanID) {
        return database.getAsyncDslContext().executeAsync(ctx -> {
            List<UUID> playerIDs = new ArrayList<>();

            List<CachedLog> logs = logRepository.getLogsWithContextAndAction(LogContext.CLAN, clanID + "", "CLAN_");
            logs.removeIf(cachedLog -> !cachedLog.getAction().equalsIgnoreCase("CLAN_CREATE")
                    && !cachedLog.getAction().equalsIgnoreCase("CLAN_JOIN"));

            logs.forEach(cachedLog -> {
                String playerID = cachedLog.getContext().get(LogContext.CLIENT);
                playerIDs.add(UUID.fromString(playerID));
            });

            return playerIDs;
        });
    }

    public Map<Long, String> getClansByPlayer(UUID playerID) {
        Map<Long, String> clans = new HashMap<>();

        List<CachedLog> logs = logRepository.getLogsWithContextAndAction(LogContext.CLIENT, playerID.toString(), "CLAN_");
        logs.removeIf(cachedLog -> !cachedLog.getAction().equalsIgnoreCase("CLAN_CREATE")
                && !cachedLog.getAction().equalsIgnoreCase("CLAN_JOIN"));

        logs.forEach(cachedLog -> {
            String clanName = cachedLog.getContext().get(LogContext.CLAN_NAME);
            String clanID = cachedLog.getContext().get(LogContext.CLAN);
            clans.put(Long.parseLong(clanID), clanName);
        });

        return clans;
    }

    public CompletableFuture<Void> addClanKill(long killID, @Nullable Clan killerClan, @Nullable Clan victimClan, double dominance) {
        return database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLANS_KILLS)
                        .set(CLANS_KILLS.KILL_ID, killID)
                        .set(CLANS_KILLS.KILLER_CLAN, killerClan != null ? killerClan.getId() : null)
                        .set(CLANS_KILLS.VICTIM_CLAN, victimClan != null ? victimClan.getId() : null)
                        .set(CLANS_KILLS.DOMINANCE, dominance)
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to add clan kill log for kill ID {}", killID, ex).submit();
                    return null;
                });
    }


    /**
     * Retrieves a list of kill logs associated with a specific clan.
     * The logs include details about killings such as killer, victim, their respective clans, dominance, and the timestamp.
     *
     * @param clan        the clan for which the kill logs are to be retrieved
     * @param clanManager the ClanManager instance used to fetch clan details and names
     * @return a list of {@code KillClanLog} objects containing detailed information about the clan's kill history
     */
    public CompletableFuture<List<KillClanLog>> getClanKillLogs(Clan clan, ClanManager clanManager) {
        return database.getAsyncDslContext().executeAsync(ctx -> {
            List<KillClanLog> killLogs = Collections.synchronizedList(new ArrayList<>());

            try {
                Result<GetClanKillLogsRecord> killLogsRecords = GET_CLAN_KILL_LOGS(ctx.configuration(), clan.getId());

                killLogsRecords.forEach(killLogRecord -> {
                    long killerId = killLogRecord.getKiller();
                    String killerName = killLogRecord.getKillerName();
                    Long killerClanId = killLogRecord.getKillerClan();

                    Optional<Clan> killerClan = killerClanId == null
                            ? Optional.empty()
                            : clanManager.getClanById(killerClanId);
                    String killerClanName = killerClan
                            .map(Clan::getName)
                            .orElse("");

                    long victimId = killLogRecord.getVictim();
                    String victimName = killLogRecord.getVictimName();
                    Long victimClanId = killLogRecord.getVictimClan();

                    Optional<Clan> victimClan = victimClanId == null
                            ? Optional.empty()
                            : clanManager.getClanById(victimClanId);
                    String victimClanName = victimClan
                            .map(Clan::getName)
                            .orElse("");

                    double dominance = killLogRecord.getDominance();
                    long time = killLogRecord.getTimeVal();

                    killLogs.add(new KillClanLog(killerName, killerId, killerClanName, killerClan.orElse(null),
                            victimName, victimId, victimClanName, victimClan.orElse(null),
                            dominance, time));
                });


            } catch (DataAccessException ex) {
                log.error("Failed to get ClanUUID logs", ex).submit();
            }

            return killLogs;
        });
    }
}
