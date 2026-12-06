package me.mykindos.betterpvp.progression.profession.mining;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.ProfessionHandler;
import me.mykindos.betterpvp.progression.profession.mining.leaderboards.MiningOresMinedLeaderboard;
import me.mykindos.betterpvp.progression.profession.mining.repository.MiningRepository;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profile.ProfessionData;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.LongUnaryOperator;

@Singleton
@CustomLog
@Getter
public class MiningHandler extends ProfessionHandler {

    private final MiningRepository miningRepository;
    private final LeaderboardManager leaderboardManager;
    private final BlockTagManager blockTagManager;

    private Map<Material, Long> experiencePerBlock = new EnumMap<>(Material.class);
    private Set<Material> leaderboardBlocks = new HashSet<>();

    @Inject
    public MiningHandler(Progression progression, ClientManager clientManager,
                         ProfessionProfileManager professionProfileManager, Provider<ProfessionNodeManager> nodeManager,
                         MiningRepository miningRepository, LeaderboardManager leaderboardManager, BlockTagManager blockTagManager) {
        super(progression, clientManager, professionProfileManager, nodeManager, "Mining");
        this.miningRepository = miningRepository;
        this.leaderboardManager = leaderboardManager;
        this.blockTagManager = blockTagManager;
    }

    public Set<Material> getLeaderboardBlocks() {
        return Collections.unmodifiableSet(leaderboardBlocks);
    }

    public long getExperienceFor(Material material) {
        return experiencePerBlock.getOrDefault(material, 0L);
    }

    public void attemptMineOre(Player player, Block block) {
        attemptMineOre(player, block, LongUnaryOperator.identity());
    }

    public void attemptMineOre(Player player, Block block, LongUnaryOperator experienceModifier) {

        ProfessionData professionData = getProfessionData(player.getUniqueId());
        if (professionData == null) return;

        long experience = getExperienceFor(block.getType());
        if (experience <= 0) {
            return; // Cancel if they don't get experience from this block
        }

        final long finalExperience = experienceModifier.applyAsLong(experience);

        // If it was player placed, grant 0 experience, so they get no XP and have a message sent anyway
        final boolean playerPlaced = blockTagManager.isPlayerPlaced(block);
        if (playerPlaced) {
            professionData.grantExperience(0, player);
            return;
        }

        // We give XP for any block that gives XP, even if it's not in the leaderboard
        professionData.grantExperience(finalExperience, player);
        clientManager.incrementStat(player, ClientStat.ORE_MINED, 1L);
        countMinedBlock(player, block.getType());
    }

    /**
     * Counts a block {@code player} mined towards their daily totals, and towards the board when it's one of its ores.
     * The caller has already checked the block gives mining experience and wasn't placed by a player.
     */
    public void countMinedBlock(Player player, Material material) {
        final Client client = clientManager.search().online(player);
        if (client == null) return;
        miningRepository.saveMinedBlock(client, material, Instant.now());

        if (!getLeaderboardBlocks().contains(material)) {
            return;
        }

        leaderboardManager.getObject("Total Ores Mined").ifPresent(leaderboard -> {
            MiningOresMinedLeaderboard oresMinedLeaderboard = (MiningOresMinedLeaderboard) leaderboard;
            oresMinedLeaderboard.add(player.getUniqueId(), 1L).whenComplete((result, throwable) -> {
                if (throwable != null) {
                    log.error("Failed to add ore count to leaderboard for player " + player.getName(), throwable).submit();
                    return;
                }

                oresMinedLeaderboard.attemptAnnounce(player, result);
            });
        });
    }

    @Override
    public String getName() {
        return "Mining";
    }

    public void loadConfig() {
        super.loadConfig();

        experiencePerBlock = new EnumMap<>(Material.class);

        var config = progression.getConfig();

        ConfigurationSection section = config.getConfigurationSection("mining.xpPerBlock");
        if (section == null) {
            section = config.createSection("mining.xpPerBlock");
        }

        for (String key : section.getKeys(false)) {
            final Material material = Material.getMaterial(key.toUpperCase());
            if (material == null) {
                continue;
            }

            experiencePerBlock.put(material, config.getLong("mining.xpPerBlock." + key));
        }
        log.info("Loaded " + experiencePerBlock.size() + " mining blocks").submit();

        final int minXpThreshold = config.getInt("mining.minLeaderboardBlockXp");

        leaderboardBlocks = new HashSet<>();
        leaderboardBlocks.addAll(experiencePerBlock.keySet());
        leaderboardBlocks.removeIf(material -> experiencePerBlock.get(material) < minXpThreshold);
    }

}
