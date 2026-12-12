package me.mykindos.betterpvp.clans.clans;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Where a clan may claim: next to its own land, away from other clans and the world border, outside a claim cooldown, up to its member-based cap, and the nearest wilderness to step out to.
 */
@Singleton
public class ClanClaimRules {

    private final ClanManager clanManager;
    private final TypedConfig<ClanRulesConfig> rules;

    @Inject
    ClanClaimRules(ClanManager clanManager, TypedConfig<ClanRulesConfig> rules) {
        this.clanManager = clanManager;
        this.rules = rules;
    }

    /**
     * Checks if the specified chunk is adjacent to any chunk claimed by other clans.
     *
     * @param chunk the chunk to check for adjacency
     * @param clan the clan that owns the specified chunk
     * @return true if the specified chunk is adjacent to a chunk claimed by other clans, false otherwise
     */
    public boolean adjacentOtherClans(@NotNull Chunk chunk, @NotNull Clan clan) {
        World world = chunk.getWorld();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Chunk testedChunk = world.getChunkAt(chunk.getX() + x, chunk.getZ() + z);
                Optional<Clan> nearbyClanOptional = clanManager.getClanByChunk(testedChunk);
                if (nearbyClanOptional.isPresent()) {
                    Clan nearbyClan = nearbyClanOptional.get();
                    if (clan.equals(nearbyClan)) {
                        continue;
                    }
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Checks if the specified chunk is adjacent to any chunk belonging to the given clan.
     *
     * @param chunk the chunk to check
     * @param clan the clan whose territory to compare against
     * @return true if the given chunk is adjacent to a chunk owned by the specified clan, false otherwise
     */
    public boolean adjacentToOwnClan(@NotNull Chunk chunk, @NotNull Clan clan) {
        World world = chunk.getWorld();
        List<Chunk> chunks = new ArrayList<>();
        //north
        chunks.add(world.getChunkAt(chunk.getX(), chunk.getZ() + 1));
        //south
        chunks.add(world.getChunkAt(chunk.getX(), chunk.getZ() - 1));
        //east
        chunks.add(world.getChunkAt(chunk.getX() - 1, chunk.getZ()));
        //west
        chunks.add(world.getChunkAt(chunk.getX() + 1, chunk.getZ()));

        for (Chunk checkChunk : chunks) {
            Clan checkChunkClan = clanManager.getClanByChunk(checkChunk).orElse(null);
            if (clan.equals(checkChunkClan)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether the specified chunk sits directly next to the world's border.
     *
     * @param chunk the chunk to check
     * @return true if the chunk borders the world border on any side, false otherwise
     */
    public boolean adjacentToWorldBorder(@NotNull Chunk chunk) {
        WorldBorder worldBorder = chunk.getWorld().getWorldBorder();
        Location center = worldBorder.getCenter();
        double halfSize = worldBorder.getSize() / 2.0;

        double minBorderX = center.getX() - halfSize;
        double maxBorderX = center.getX() + halfSize;
        double minBorderZ = center.getZ() - halfSize;
        double maxBorderZ = center.getZ() + halfSize;

        int westBorderChunkX = getInnerBorderChunk(minBorderX, false);
        int eastBorderChunkX = getInnerBorderChunk(maxBorderX, true);
        int northBorderChunkZ = getInnerBorderChunk(minBorderZ, false);
        int southBorderChunkZ = getInnerBorderChunk(maxBorderZ, true);

        return chunk.getX() == westBorderChunkX
                || chunk.getX() == eastBorderChunkX
                || chunk.getZ() == northBorderChunkZ
                || chunk.getZ() == southBorderChunkZ;
    }

    private int getInnerBorderChunk(double borderCoordinate, boolean positiveSide) {
        double innerCoordinate = positiveSide ? Math.nextDown(borderCoordinate) : Math.nextUp(borderCoordinate);
        return (int) Math.floor(innerCoordinate / 16.0D);
    }

    /**
     * Applies a cooldown period to a disbanded claim in the specified clan territory.
     *
     * @param clanTerritory the territory associated with the clan where the disband claim cooldown is to be applied
     */
    public void applyDisbandClaimCooldown(ClanTerritory clanTerritory) {
        setClaimCooldown(clanTerritory.getWorldChunk(), (long) (rules.get().getClaimDisbandCooldownSeconds() * 1000L));
    }

    /**
     * Sets a claim cooldown on the specified chunk by storing the cooldown expiration timestamp
     * in the chunk's persistent data container.
     *
     * @param chunk the chunk for which the claim cooldown is being set
     * @param duration the cooldown duration in milliseconds to be added to the current time
     */
    public void setClaimCooldown(Chunk chunk, long duration) {
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        pdc.set(ClansNamespacedKeys.CLAIM_COOLDOWN, PersistentDataType.LONG, System.currentTimeMillis() + duration);
    }

    /**
     * Retrieves the remaining cooldown time for claiming a specific chunk.
     *
     * @param chunk The chunk for which the claim cooldown is being checked.
     * @return The remaining claim cooldown in milliseconds. If the cooldown has expired, 0 is returned.
     */
    public long getRemainingClaimCooldown(Chunk chunk) {
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        final long endTime = pdc.getOrDefault(ClansNamespacedKeys.CLAIM_COOLDOWN, PersistentDataType.LONG, 0L);
        if (endTime < System.currentTimeMillis()) {
            return 0;
        }
        return endTime - System.currentTimeMillis();
    }

    public int getMaximumClaimsForClan(Clan clan) {
        final ClanRulesConfig config = rules.get();
        return Math.min(config.getMaxClaims(),
                config.getBaseClaims() + (clan.getMembers().size() * config.getBonusClaimsPerMember()));
    }

    /**
     * Finds the closest wilderness location to the specified player by scanning nearby chunks
     * and identifying those that are not claimed by any clan. Attempts to return the closest
     * safe block location in one of these wilderness chunks.
     *
     * @param player The player whose closest wilderness location is to be determined.
     * @return The location of the closest wilderness area, adjusted to be above ground, or null
     * if no wilderness area is available within the scanned radius.
     */
    @NotNull
    public Optional<Location> closestWilderness(Player player) {
        int maxChunksRadiusToScan = 3;
        List<Chunk> chunks = new ArrayList<>();

        Chunk playerChunk = player.getChunk();
        World world = player.getWorld();

        for (int i = -maxChunksRadiusToScan; i < maxChunksRadiusToScan; i++) {
            for (int j = -maxChunksRadiusToScan; j < maxChunksRadiusToScan; j++) {
                Chunk chunk = world.getChunkAt(playerChunk.getX() + i, playerChunk.getZ() + j);
                if (clanManager.getClanByChunk(chunk).isEmpty()) {
                    chunks.add(chunk);
                }
            }
        }

        while (!chunks.isEmpty()) {
            Chunk chunk = UtilWorld.closestChunkToPlayer(chunks, player);

            //this should not ever happen
            if (chunk == null) continue;

            List<Location> locations = new ArrayList<>();

            int y = (int) player.getY();
            for (int i = 0; i < 16; i++) {
                for (int j = 0; j < 16; j++) {
                    locations.add(chunk.getBlock(i, y, j).getLocation().toHighestLocation());
                }
            }

            Optional<Location> locationOptional = locations.stream()
                    .filter(location -> location.getWorld().getWorldBorder().isInside(location))
                    .min(Comparator.comparingInt(a -> (int) player.getLocation().distanceSquared(a)));

            if (locationOptional.isEmpty()) {
                //try a new chunk if all locations are out of the border
                chunks.remove(chunk);
                continue;
            }

            //to prevent getting stuck in a block, add 1 to Y
            return Optional.of(locationOptional.get().add(0.5, 1, 0.5));
        }
        return Optional.empty();
    }

    /**
     * Finds the closest wilderness location moving backwards from the player's current direction.
     * This method checks backwards along the player's current direction up to a maximum of 64 steps
     * to locate a wilderness area that is not part of any clan territory.
     *
     * @param player the player whose location and direction will be used to find wilderness
     * @return the closest wilderness location backwards from the player's current location,
     *         or null if no wilderness location is found within the checked range
     */
    public Location closestWildernessBackwards(Player player) {
        List<Location> locations = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            Location location = player.getLocation().add(player.getLocation().getDirection().multiply(i * -1));
            Optional<Clan> clanOptional = clanManager.getClanByLocation(location);
            if (clanOptional.isEmpty()) {
                locations.add(location);
                break;
            }
        }

        if (!locations.isEmpty()) {

            locations.sort(Comparator.comparingInt(a -> (int) player.getLocation().distance(a)));
            return locations.get(0);
        }
        return null;

    }
}
