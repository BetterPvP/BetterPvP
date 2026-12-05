package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.insurance.Insurance;
import me.mykindos.betterpvp.clans.clans.insurance.InsuranceType;
import me.mykindos.betterpvp.clans.database.jooq.tables.records.ClanInsuranceRecord;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_INSURANCE;

/**
 * The blocks a clan has insured against being broken or placed during a pillage, in the {@code clan_insurance} table.
 */
@CustomLog
@Singleton
public class ClanInsuranceStore {

    private final Database database;

    @Inject
    ClanInsuranceStore(Database database) {
        this.database = database;
    }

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
                    .forEach(insuranceRecord -> insurance.add(insurance(insuranceRecord, world)));
        } catch (Exception ex) {
            log.error("Failed to load insurance for {}", clan.getId(), ex).submit();
        }

        return insurance;
    }

    /** The insurance of every clan in {@code realm}, keyed by clan and oldest first, read in one query. */
    public Map<Long, List<Insurance>> getInsuranceInRealm(int realm) {
        final World world = Bukkit.getWorld(BPvPWorld.MAIN_WORLD_NAME);
        final Map<Long, List<Insurance>> insurance = new HashMap<>();
        try {
            database.getDslContext()
                    .selectFrom(CLAN_INSURANCE)
                    .where(CLAN_INSURANCE.CLAN.in(ClanRepository.inRealm(realm)))
                    .orderBy(CLAN_INSURANCE.TIME.asc())
                    .fetch()
                    .forEach(insuranceRecord -> insurance.computeIfAbsent(insuranceRecord.getClan(),
                                    clan -> Collections.synchronizedList(new ArrayList<>()))
                            .add(insurance(insuranceRecord, world)));
        } catch (Exception ex) {
            log.error("Failed to load the clan insurance of realm {}", realm, ex).submit();
        }
        return insurance;
    }

    private static Insurance insurance(ClanInsuranceRecord insuranceRecord, World world) {
        InsuranceType insuranceType = InsuranceType.valueOf(insuranceRecord.get(CLAN_INSURANCE.INSURANCE_TYPE));
        Material material = Material.valueOf(insuranceRecord.get(CLAN_INSURANCE.MATERIAL));
        String blockData = insuranceRecord.get(CLAN_INSURANCE.DATA);
        long time = insuranceRecord.get(CLAN_INSURANCE.TIME);
        int blockX = insuranceRecord.get(CLAN_INSURANCE.X);
        int blockY = insuranceRecord.get(CLAN_INSURANCE.Y);
        int blockZ = insuranceRecord.get(CLAN_INSURANCE.Z);

        Location blockLocation = new Location(world, blockX, blockY, blockZ);
        return new Insurance(time, material, blockData, insuranceType, blockLocation);
    }
}
