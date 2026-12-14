package me.mykindos.betterpvp.clans.clans;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.events.ClanDominanceChangeEvent;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.pillage.PillageHandler;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageStartEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Map;
import java.util.Optional;

/**
 * What a kill between enemy clans does to their dominance, starting a pillage when it reaches full, and how dominance
 * reads to a player.
 */
@Singleton
public class ClanDominance {

    private final Clans clans;
    private final Map<Integer, Double> dominanceScale;
    private final Provider<ClanWriter> writer;
    private final TypedConfig<ClanRulesConfig> rules;
    private final PillageHandler pillages;

    @Inject
    ClanDominance(Clans clans, ClanRelationStore relations, Provider<ClanWriter> writer,
                  TypedConfig<ClanRulesConfig> rules, PillageHandler pillages) {
        this.clans = clans;
        this.dominanceScale = relations.getDominanceScale();
        this.writer = writer;
        this.rules = rules;
        this.pillages = pillages;
    }

    /**
     * Calculates the dominance gain for a kill operation based on the sizes of the killed and killer squads.
     * The calculation may depend on a fixed dominance gain or a dynamic scaling mechanism using a dominance scale.
     *
     * @param killedSquadSize the number of members in the squad that was killed
     * @param killerSquadSize the number of members in the squad that performed the kill
     * @return the dominance gain resulting from the kill operation
     */
    public double getDominanceForKill(int killedSquadSize, int killerSquadSize) {
        final ClanRulesConfig config = rules.get();
        if (config.isFixedDominanceGain()) {
            return config.getDominanceGain();
        }

        final int maxClanMembers = config.getMaxMembers();
        int sizeOffset = Math.min(maxClanMembers,
                maxClanMembers - Math.min(killerSquadSize - killedSquadSize, maxClanMembers));
        return dominanceScale.getOrDefault(sizeOffset, 6D);
    }

    /**
     * Applies dominance changes between two clans based on a kill event.
     *
     * This method determines the dominance impact when one clan (killed) is defeated by another clan (killer).
     * It checks multiple conditions, such as whether both clans are valid, are enemies, and whether dominance settings
     * allow for an increase. Dominance is then adjusted accordingly for both clans, triggering events and recording the
     * change through the clan writer.
     *
     * @param killed the clan that was defeated in the kill event; must not be null.
     * @param killer the clan that initiated the kill and gains dominance; must not be null.
     * @return the dominance the kill is worth, or 0 when dominance doesn't apply to these two clans
     */
    public double applyDominance(IClan killed, IClan killer) {
        if (!rules.get().isDominanceEnabled()) return 0;
        if (killed == null || killer == null) return 0;
        if (killed.equals(killer)) return 0;
        if (!killed.isEnemy(killer)) return 0;

        ClanEnemy killedEnemy = killed.getEnemy(killer).orElseThrow();
        ClanEnemy killerEnemy = killer.getEnemy(killed).orElseThrow();

        int killerSize = killer.getMembers().size();
        int killedSize = killed.getMembers().size();

        double dominance = getDominanceForKill(killedSize, killerSize);

        if (!rules.get().isPillageEnabled() && (killerEnemy.getDominance() + dominance) >= 100) {
            //pillaging is disabled, so stop a pillage from happening
            return dominance;
        }

        // If the killed players clan has no dominance on the killer players clan, then give dominance to the killer
        if (killedEnemy.getDominance() == 0) {
            killerEnemy.addDominance(dominance);
        }
        killedEnemy.takeDominance(dominance);

        UtilServer.callEvent(new ClanDominanceChangeEvent(null, killer));
        UtilServer.callEvent(new ClanDominanceChangeEvent(null, killed));

        killed.messageClan("clans.combat.dominance-lost", new Object[]{
                Component.text(dominance + "%", NamedTextColor.RED),
                Component.text(killer.getName(), NamedTextColor.RED),
                UtilMessage.deserialize(getDominanceString(killed, killer))
        }, null, true);
        killer.messageClan("clans.combat.dominance-gained", new Object[]{
                Component.text(dominance + "%", NamedTextColor.GREEN),
                Component.text(killed.getName(), NamedTextColor.RED),
                UtilMessage.deserialize(getDominanceString(killer, killed))
        }, null, true);

        writer.get().killDominance(killer, killerEnemy, killed, killedEnemy, dominance);

        if (killerEnemy.getDominance() == 100) {
            startPillage(killer, killed);
        }
        return dominance;
    }

    /**
     * Asks the Clans service to start the pillage, and starts it here only when this request is the one that did. Kills
     * on two servers at once can both reach full dominance, and the pillage must start once. The service announces the
     * pillage before it answers, so this server may already track it, and the start then runs on that one.
     */
    private void startPillage(IClan killer, IClan killed) {
        final Pillage pillage = new Pillage(killer, killed);
        final long now = System.currentTimeMillis();
        pillage.setPillageStartTime(now);
        pillage.setPillageFinishTime(now + rules.get().getPillageDurationMinutes() * 60_000L);
        pillage.setAbsolutionFinishTime(pillage.getPillageFinishTime());
        writer.get().pillage(pillage).thenAccept(started -> {
            if (started) {
                UtilServer.runTask(clans, () -> UtilServer.callEvent(new PillageStartEvent(
                        pillages.getPillage(killer, killed).orElse(pillage))));
            }
        });
    }

    /**
     * Calculates and retrieves a string representation of the dominance relationship
     * between two clans. The returned string includes the dominance value and indicates
     * any changes that may occur with the next kill, based on dominance thresholds.
     *
     * @param clan the clan for which the dominance string is being calculated
     * @param enemyClan the enemy clan to compare dominance against
     * @return a string representation of the dominance status between the two clans,
     *         or an empty string if no significant dominance relationship is found
     */
    public String getDominanceString(IClan clan, IClan enemyClan) {
        Optional<ClanEnemy> enemyOptional = clan.getEnemy(enemyClan);
        Optional<ClanEnemy> theirEnemyOptional = enemyClan.getEnemy(clan);
        if (enemyOptional.isPresent() && theirEnemyOptional.isPresent()) {

            ClanEnemy enemy = enemyOptional.get();
            ClanEnemy theirEnemy = theirEnemyOptional.get();


            String text;
            if (enemy.getDominance() > 0) {
                boolean nextKillDoms = enemy.getDominance()
                        + getDominanceForKill(enemyClan.getSquadCount(), clan.getSquadCount()) >= 100;
                text = (nextKillDoms ? "<light_purple>+" : "<green>+") + enemy.getDominance() + "%";
            } else if (theirEnemy.getDominance() > 0) {
                boolean nextKillDoms = theirEnemy.getDominance()
                        + getDominanceForKill(clan.getSquadCount(), enemyClan.getSquadCount()) >= 100;
                text = (nextKillDoms ? "<light_purple>-" : "<red>-") + theirEnemy.getDominance() + "%";
            } else {
                return "";
            }
            return "<gray> (" + text + "<gray>)";
        }
        return "";
    }

    /**
     * Generates a simple dominance string representation between two clans based on their dominance values.
     *
     * @param clan the clan for which the dominance interaction is being calculated
     * @param enemyClan the enemy clan against which the dominance interaction is being calculated
     * @return a {@link Component} representing the dominance status, which may include a dominance percentage
     *         with associated color codes indicating the state, or an empty component if dominance is not present
     */
    public Component getSimpleDominanceString(IClan clan, IClan enemyClan) {
        Optional<ClanEnemy> enemyOptional = clan.getEnemy(enemyClan);
        Optional<ClanEnemy> theirEnemyOptional = enemyClan.getEnemy(clan);
        if (enemyOptional.isPresent() && theirEnemyOptional.isPresent()) {

            ClanEnemy enemy = enemyOptional.get();
            ClanEnemy theirEnemy = theirEnemyOptional.get();


            if (theirEnemy.getDominance() == 0 && enemy.getDominance() == 0) {
                return Component.text(" 0", NamedTextColor.WHITE);
            }
            // Same sign and colour as getDominanceString: plus when the clan is ahead of the enemy
            if (enemy.getDominance() > 0) {
                boolean nextKillDoms = enemy.getDominance()
                        + getDominanceForKill(enemyClan.getSquadCount(), clan.getSquadCount()) >= 100;
                return Component.text(" +" + enemy.getDominance() + "%",
                        nextKillDoms ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.GREEN);
            } else {
                boolean nextKillDoms = theirEnemy.getDominance()
                        + getDominanceForKill(clan.getSquadCount(), enemyClan.getSquadCount()) >= 100;
                return Component.text(" -" + theirEnemy.getDominance() + "%",
                        nextKillDoms ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.RED);
            }

        }
        return Component.empty();
    }
}
