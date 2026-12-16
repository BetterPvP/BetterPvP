package me.mykindos.betterpvp.clans.clans;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.insurance.Insurance;
import me.mykindos.betterpvp.clans.clans.insurance.InsuranceType;
import me.mykindos.betterpvp.clans.clans.leaderboard.ClanLeaderboard;
import me.mykindos.betterpvp.clans.clans.leveling.ClanPerkManager;
import me.mykindos.betterpvp.clans.clans.pillage.PillageHandler;
import me.mykindos.betterpvp.clans.clans.repository.ClanInsuranceStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.clans.zone.ClanZones;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.clans.ClansStat;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.core.stats.Leaderboard;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.Zones;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Door;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;

@CustomLog
@Singleton
public class ClanManager extends Manager<Long, Clan> {

    private final Clans clans;

    @Getter
    private final ClanRepository repository;
    private final ClanMemberStore members;
    private final ClanRelationStore relations;
    private final ClanTerritoryStore territories;
    private final ClanInsuranceStore insuranceStore;

    private final ClientManager clientManager;
    @Getter
    private final PillageHandler pillageHandler;

    private final LeaderboardManager leaderboardManager;

    @Getter
    private final ZoneManager zoneManager;

    // A provider, since the writer reads clans through this manager.
    private final Provider<ClanWriter> writer;

    private final TypedConfig<ClanRulesConfig> rules;

    @Getter
    private final ConcurrentLinkedQueue<Insurance> insuranceQueue;

    @Inject
    ClanManager(Clans clans, ClanRepository repository, ClanMemberStore members, ClanRelationStore relations,
                ClanTerritoryStore territories, ClanInsuranceStore insuranceStore, ClientManager clientManager,
                PillageHandler pillageHandler, LeaderboardManager leaderboardManager, ZoneManager zoneManager,
                Provider<ClanWriter> writer, TypedConfig<ClanRulesConfig> rules) {
        this.clans = clans;
        this.members = members;
        this.relations = relations;
        this.territories = territories;
        this.insuranceStore = insuranceStore;
        this.rules = rules;
        this.writer = writer;
        this.repository = repository;
        this.clientManager = clientManager;
        this.pillageHandler = pillageHandler;
        this.leaderboardManager = leaderboardManager;
        this.zoneManager = zoneManager;
        this.insuranceQueue = new ConcurrentLinkedQueue<>();

        ClanPerkManager.getInstance().init();
    }

    /**
     * Retrieves a clan based on its unique identifier.
     * If the provided ID is null, an empty {@code Optional} is returned.
     *
     * @param id the unique identifier of the clan, or null if no ID is specified
     * @return an {@code Optional} containing the clan if found, or an empty {@code Optional} if no clan exists for the given ID or if the ID is null
     */
    public Optional<Clan> getClanById(@Nullable Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(objects.get(id));
    }

    /**
     * Retrieves the clan associated with the specified client.
     *
     * @param client the client whose clan is to be retrieved
     * @return an Optional containing the clan associated with the client, or an empty Optional if no clan is found
     */
    public Optional<Clan> getClanByClient(Client client) {
        return getClanByPlayer(client.getUniqueId());
    }

    /**
     * Retrieves the clan that the given player is a member of by searching through the available clans.
     * This method performs an expensive operation by iterating over all clans to find a match.
     *
     * @param player the player whose clan membership is being searched
     * @return an {@code Optional} containing the clan the player belongs to, or an empty {@code Optional} if the player isn't in any clan
     */
    public Optional<Clan> expensiveGetClanByPlayer(Player player) {
        return objects.values().stream()
                .filter(clan -> clan.getMemberByUUID(player.getUniqueId()).isPresent()).findFirst();

    }

    /**
     * Retrieves the clan associated with the given player, if any.
     *
     * @param player the player for whom to retrieve the associated clan; must not be null
     * @return an Optional containing the clan if the player is part of one, or an empty Optional if not
     */
    public Optional<Clan> getClanByPlayer(Player player) {

        if (player != null && player.hasMetadata("clan")) {
            List<MetadataValue> clan = player.getMetadata("clan");
            if (!clan.isEmpty()) {
                try {
                    Optional<Long> clanId = Optional.ofNullable(clan.getFirst())
                            .map(metaRecord -> (Long) metaRecord.value());
                    return clanId.flatMap(this::getClanById);
                } catch (ClassCastException ex) {
                    log.error("Invalid clan ID type", ex).submit();
                    return Optional.empty();
                }
            }
        }


        return Optional.empty();
    }

    /**
     * Retrieves the clan associated with a player identified by their unique UUID.
     * If the player is online, their clan is determined through their player instance.
     * If the player is offline, the clan is identified by searching through the stored clans.
     *
     * @param uuid the unique identifier of the player whose clan is to be retrieved
     * @return an {@code Optional} containing the player's clan if found,
     *         or an empty {@code Optional} if no associated clan exists
     */
    public Optional<Clan> getClanByPlayer(UUID uuid) {
        final Player player = Bukkit.getPlayer(uuid);
        if (player == null) {
            return objects.values().stream()
                    .filter(clan -> clan.getMemberByUUID(uuid).isPresent()).findFirst();
        }

        return getClanByPlayer(player);
    }

    /**
     * Retrieves a clan with the specified name.
     *
     * @param name the name of the clan to search for; this parameter is case-insensitive
     * @return an {@code Optional} containing the {@code Clan} if one exists with the specified name,
     *         or an empty {@code Optional} if no such clan is found
     */
    public Optional<Clan> getClanByName(String name) {
        return objects.values().stream().filter(clan -> clan.getName().equalsIgnoreCase(name)).findFirst();
    }

    /**
     * Retrieves a clan associated with the specified location.
     *
     * @param location the location to check for an associated clan
     * @return an {@link Optional} containing the clan if one exists at the given location, or an empty {@link Optional} if no clan is found
     */
    public Optional<Clan> getClanByLocation(Location location) {
        return getClanByChunk(location.getChunk());
    }

    /**
     * Retrieves the clan that owns the specified chunk, if any.
     *
     * @param chunk the chunk to check for clan ownership
     * @return an {@link Optional} containing the clan that owns the chunk, or an empty {@link Optional}
     *         if the chunk is not owned by any clan
     */
    public Optional<Clan> getClanByChunk(Chunk chunk) {
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        Long clanid = null;

        try {
            // Try to get as LONG first
            clanid = pdc.get(ClansNamespacedKeys.CLAN, PersistentDataType.LONG);
        } catch (IllegalArgumentException e) {
            // TODO we can remove this after a new map, just stopping error spam for now due to legacy data
        }
        if (clanid == null) {
            return Optional.empty();
        }

        return getClanById(clanid);
    }

    /**
     * Retrieves an optional Clan by matching the given chunk string to a chunk in the clan's territory.
     *
     * @param serialized the serialized representation of a chunk to match against clan territories
     * @return an {@code Optional<Clan>} containing the clan whose territory matches the given chunk string,
     *         or an empty {@code Optional} if no match is found
     */
    public Optional<Clan> getClanByChunkString(String serialized) {
        return objects.values().stream()
                .filter(clan -> clan.getTerritory().stream()
                        .anyMatch(territory -> territory.getChunk().equalsIgnoreCase(serialized))).findFirst();
    }

    /**
     * Checks whether the target player belongs to the same clan as the specified player.
     *
     * @param player the player whose clan membership is to be checked.
     * @param target the target player to verify clan membership against.
     * @return true if both players belong to the same clan; false otherwise.
     */
    public boolean isClanMember(Player player, Player target) {
        Optional<Clan> aClanOptional = getClanByPlayer(player);
        Optional<Clan> bClanOptional = getClanByPlayer(target);

        if (aClanOptional.isEmpty() || bClanOptional.isEmpty()) return false;

        return aClanOptional.equals(bClanOptional);

    }

    /**
     * Determines the relationship between two clans based on their current status
     * and interactions (e.g., allies, enemies, pillaging).
     *
     * @param clanA The first clan to evaluate. Can be null.
     * @param clanB The second clan to evaluate. Can be null.
     * @return The relationship between the two clans as a {@link ClanRelation}.
     *         If either clan is null, {@code ClanRelation.NEUTRAL} is returned.
     *         If both clans are the same, {@code ClanRelation.SELF} is returned. Other
     *         specific relationships (e.g., ally, enemy, pillage) are determined
     *         based on their interactions.
     */
    public ClanRelation getRelation(@Nullable IClan clanA, @Nullable IClan clanB) {
        if (clanA == null || clanB == null) {
            return ClanRelation.NEUTRAL;
        } else if (clanA.equals(clanB)) {
            return ClanRelation.SELF;
        } else if (clanB.hasTrust(clanA)) {
            return ClanRelation.ALLY_TRUST;
        } else if (clanA.isAllied(clanB)) {
            return ClanRelation.ALLY;
        } else if (clanA.isEnemy(clanB)) {
            return ClanRelation.ENEMY;
        } else if (pillageHandler.isPillaging(clanA, clanB)) {
            return ClanRelation.PILLAGE;
        } else if (pillageHandler.isPillaging(clanB, clanA)) {
            return ClanRelation.PILLAGE;
        }

        return ClanRelation.NEUTRAL;
    }

    /**
     * Determines if a specific player has access to a designated location based on various checks,
     * such as clan affiliations, administrative privileges, and clan relations.
     *
     * @param player   The player whose access is being checked.
     * @param location The location where access is being evaluated.
     * @return true if the player has access to the location; false otherwise.
     */
    public boolean hasAccess(Player player, Location location) {
        Optional<Clan> playerClanOptional = getClanByPlayer(player);
        Optional<Clan> locationClanOptional = getClanByLocation(location);

        Client client = clientManager.search().online(player);
        if (client.isAdministrating()) {
            return true;
        }

        if (locationClanOptional.isEmpty()) return true;
        if (playerClanOptional.isEmpty()) return false;

        Clan playerClan = playerClanOptional.get();
        Clan locationClan = locationClanOptional.get();

        if (pillageHandler.isPillaging(playerClan, locationClan) && locationClan.getCore().isDead()) {
            return true;
        }

        ClanRelation relation = getRelation(playerClan, locationClan);

        return relation == ClanRelation.SELF || (relation == ClanRelation.ALLY_TRUST && locationClan.isOnline());
    }

    public boolean isPillageEnabled() {
        return rules.get().isPillageEnabled();
    }

    public boolean isDominanceEnabled() {
        return rules.get().isDominanceEnabled();
    }

    /**
     * Determines if the specified player is eligible to teleport based on their
     * current status in the game.
     *
     * @param player the player whose teleportation eligibility is being checked
     * @return true if the player can teleport, false otherwise
     */
    public boolean canTeleport(Player player) {
        Gamer gamer = clientManager.search().online(player).getGamer();
        return !gamer.isInCombat();
    }

    /**
     * Determines whether the target player is an ally of the given player.
     *
     * @param player the player to check alliances for
     * @param target the target player to check if they are an ally
     * @return true if the target player is an ally of the given player; false otherwise
     */
    public boolean isAlly(Player player, Player target) {
        return player.equals(target) || getAllies(player).stream().anyMatch(o -> Objects.equals(o.getUuid(), target.getUniqueId()));
    }

    /**
     * Retrieves a list of allies for the player. This includes members of the player's clan
     * and members of all allied clans.
     *
     * @param player the player whose allies are to be retrieved
     * @return a list of allies, including members of the player's clan and allied clans.
     *         If the player does not belong to any clan, an empty list is returned.
     */
    public List<ClanMember> getAllies(Player player) {
        ArrayList<ClanMember> allyList = new ArrayList<>(List.of());
        Optional<Clan> clanOptional = getClanByPlayer(player);

        if (clanOptional.isEmpty()) {
            return allyList;
        }

        Clan mainClan = clanOptional.get();
        allyList.addAll(mainClan.getMembers());

        for (ClanAlliance clanAlliance : mainClan.getAlliances()) {
            allyList.addAll(clanAlliance.getClan().getMembers());
        }
        return allyList;
    }

    /**
     * Determines if the specified player can inflict damage on the target player
     * based on their clans, relations, and location-specific rules.
     *
     * @param player the player attempting to inflict damage
     * @param target the intended target player
     * @return true if the player can hurt the target under the given conditions,
     *         false otherwise
     */
    public boolean canHurt(Player player, Player target) {
        Clan playerClan = getClanByPlayer(player).orElse(null);
        Clan targetClan = getClanByPlayer(target).orElse(null);
        ClanRelation relation = getRelation(playerClan, targetClan);

        if (zoneManager.hasTagAt(target.getLocation(), Zones.SAFE)) {
            Gamer gamer = clientManager.search().online(target).getGamer();
            if (!gamer.isInCombat() && relation != ClanRelation.PILLAGE) {
                return false;
            }
        }

        return relation != ClanRelation.SELF && relation != ClanRelation.ALLY && relation != ClanRelation.ALLY_TRUST;
    }

    /**
     * Checks if the specified player can cast abilities or perform certain actions
     * based on their current location, clan affiliation, and combat status.
     *
     * @param player the player whose ability to cast is being checked
     * @return {@code true} if the player is allowed to cast abilities,
     *          {@code false} otherwise
     */
    public boolean canCast(Player player) {
        if (zoneManager.hasTagAt(player.getLocation(), Zones.SAFE)) {
            // Allow using skills in a safezone while participating in a pillage
            Clan playerClan = getClanByPlayer(player).orElse(null);
            if (playerClan != null && getPillageHandler().getActivePillages().stream().anyMatch(pillage ->
                    pillage.getPillager().getName().equals(playerClan.getName())
                            || pillage.getPillaged().getName().equals(playerClan.getName()))) {
                return true;
            }

            Gamer gamer = clientManager.search().online(player).getGamer();
            return gamer.isInCombat();
        }

        return true;
    }

    /**
     * Adds insurance for a clan based on the block and insurance type provided.
     *
     * @param clan the clan for which insurance is being added
     * @param block the block related to the insurance
     * @param insuranceType the type of insurance being applied
     */
    public void addInsurance(Clan clan, Block block, InsuranceType insuranceType) {


        Block targetBlock = block;

        if(targetBlock.getBlockData() instanceof Door door) {
            if(door.getHalf() == Bisected.Half.TOP) {
                targetBlock = block.getRelative(0, -1, 0);
            }
        }

        Insurance insurance = new Insurance(System.currentTimeMillis(), targetBlock.getType(), targetBlock.getBlockData().getAsString(),
                insuranceType, targetBlock.getLocation());
        insuranceStore.saveInsurance(clan, insurance);
        clan.getInsurance().add(insurance);
    }

    /**
     * Initiates the rollback process for all insurance policies associated with the specified clan.
     * The process involves reversing the order of the insurance policies, adding them to a rollback queue,
     * removing all insurances from the persistent storage, and clearing the clan's current insurance list.
     *
     * @param clan the clan whose insurance policies will be rolled back
     */
    public void startInsuranceRollback(Clan clan) {
        List<Insurance> insuranceList = clan.getInsurance();
        insuranceList.sort(Collections.reverseOrder());
        getInsuranceQueue().addAll(insuranceList);
        clan.getInsurance().clear();
    }

    public void deleteInsuranceForClan(Clan clan) {
        insuranceStore.deleteInsuranceForClan(clan);
    }

    /** Every clan of a realm as stored, with the rows that belong to it keyed by clan id. */
    public record StoredRealm(ClanRepository.StoredClans clans, Map<Long, List<ClanTerritory>> territory,
                              Map<Long, Map<Long, Boolean>> alliances, Map<Long, Map<Long, Integer>> enemies,
                              Map<Long, List<ClanMember>> members, Map<Long, List<Insurance>> insurance) {
    }

    /** Reads this realm's clans off the main thread, in the same eight queries however many clans it has. */
    public CompletableFuture<StoredRealm> readAll() {
        final int realm = Core.getCurrentRealm().getId();
        return repository.readAsync(() -> new StoredRealm(repository.readAll(realm),
                territories.getTerritoryInRealm(realm), relations.getAlliancesInRealm(realm),
                relations.getEnemiesInRealm(realm), members.getMembersInRealm(realm),
                insuranceStore.getInsuranceInRealm(realm)));
    }

    /** Puts the clans {@link #readAll} read into this server. On the main thread, since it builds items. */
    public void load(StoredRealm stored) {
        final List<Clan> loaded = repository.build(stored.clans());
        // Every clan is added before any is linked, so allies and enemies are found whatever the order
        loaded.forEach(clan -> addObject(clan.getId(), clan));

        loaded.forEach(clan -> {
            final long id = clan.getId();
            clan.setTerritory(stored.territory().getOrDefault(id, new ArrayList<>()));
            clan.setAlliances(alliances(stored.alliances().getOrDefault(id, Map.of())));
            clan.setEnemies(enemies(stored.enemies().getOrDefault(id, Map.of())));
            clan.setMembers(stored.members().getOrDefault(id, new ArrayList<>()));
            clan.setInsurance(stored.insurance().getOrDefault(id, Collections.synchronizedList(new ArrayList<>())));
        });

        log.info("Loaded {} clans", loaded.size()).submit();
        leaderboardManager.getObject("Clans").ifPresent(Leaderboard::forceUpdate);
    }

    private List<ClanAlliance> alliances(Map<Long, Boolean> stored) {
        final List<ClanAlliance> alliances = new ArrayList<>();
        stored.forEach((allyId, trusted) -> getClanById(allyId).ifPresentOrElse(
                ally -> alliances.add(new ClanAlliance(ally, trusted)),
                () -> log.warn("Could not find clan with id {}", allyId).submit()));
        return alliances;
    }

    private List<ClanEnemy> enemies(Map<Long, Integer> stored) {
        final List<ClanEnemy> enemies = new ArrayList<>();
        stored.forEach((enemyId, dominance) -> getClanById(enemyId)
                .ifPresent(enemy -> enemies.add(new ClanEnemy(enemy, dominance))));
        return enemies;
    }

    /**
     * Determines if the specified player is within a safe zone.
     *
     * @param player the player whose location is to be checked
     * @return true if the player is in a safe zone, false otherwise
     */
    public boolean isInSafeZone(Player player) {
        return isSafe(player.getLocation());
    }

    /**
     * Determines if the specified location is inside a safe zone.
     *
     * @param location the location to check
     * @return true if the location is covered by a zone tagged {@link Zones#SAFE}, false otherwise
     */
    public boolean isSafe(Location location) {
        return zoneManager.hasTagAt(location, Zones.SAFE);
    }

    /**
     * Determines if the specified location is inside a Fields resource zone.
     *
     * @param location the location to check
     * @return true if the location is covered by a zone tagged {@link ClanZones#FIELDS}, false otherwise
     */
    public boolean isFields(Location location) {
        return zoneManager.hasTagAt(location, ClanZones.FIELDS);
    }

    /**
     * Determines if the specified location is part of a lake owned by a clan.
     *
     * @param location the location to check.
     * @return true if the location is part of a lake owned by a clan, false otherwise.
     */
    public boolean isLake(Location location) {
        Optional<Clan> clan = getClanByLocation(location);
        return clan.filter(this::isLake).isPresent();
    }

    /**
     * Checks whether the given clan's name is "Lake", ignoring case.
     *
     * @param clan The clan to check.
     * @return true if the clan's name is "Lake", ignoring case; false otherwise.
     */
    public boolean isLake(Clan clan) {
        return (clan.getName().equalsIgnoreCase("Lake"));
    }

    /**
     * Retrieves the clan leaderboard from the leaderboard manager.
     *
     * @return the {@code ClanLeaderboard} instance if present; {@code null} otherwise.
     */
    public ClanLeaderboard getLeaderboard() {
        Optional<Leaderboard<?, ?>> clans = leaderboardManager.getObject("Clans");
        return (ClanLeaderboard) clans.orElse(null);
    }

    public ClansStat.ClansStatBuilder<?, ?> addClanInfo(Player player, ClansStat.ClansStatBuilder<?, ?> builder) {
        this.getClanByPlayer(player).ifPresentOrElse((clan) -> {
            builder.clanName(clan.getName());
            builder.clanId(clan.getId());
        },
                () -> {
            builder.clanName(ClansStat.NO_CLAN_NAME);
            builder.clanId(null);
                });
        return builder;
    }

}
