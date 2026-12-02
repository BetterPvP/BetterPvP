package me.mykindos.betterpvp.clans.clans;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Clan rules from {@code config.yml}: how many claims a clan gets, how dominance moves, whether pillaging is on and how
 * long a pillage lasts, and how big a clan can be.
 */
@Value
public class ClanRulesConfig {

    int baseClaims;
    int bonusClaimsPerMember;
    int maxClaims;
    double claimDisbandCooldownSeconds;
    boolean pillageEnabled;
    int pillageDurationMinutes;
    boolean dominanceEnabled;
    boolean fixedDominanceGain;
    double dominanceGain;
    int maxMembers;

    public static ClanRulesConfig read(ExtendedYamlConfiguration config) {
        return new ClanRulesConfig(
                config.getOrSaveInt("clans.claims.baseAmountOfClaims", 3),
                config.getOrSaveInt("clans.claims.bonusClaimsPerMember", 1),
                config.getOrSaveInt("clans.claims.maxAmountOfClaims", 9),
                config.getOrSaveObject("clans.claims.disbandCooldown", 900.0, Double.class),
                config.getOrSaveBoolean("clans.pillage.enabled", true),
                config.getOrSaveInt("clans.pillage.duration", 10),
                config.getOrSaveBoolean("clans.dominance.enabled", true),
                config.getOrSaveBoolean("clans.dominance.fixed.enabled", true),
                config.getOrSaveObject("clans.dominance.fixed.delta", 5.0, Double.class),
                config.getOrSaveInt("clans.members.max", 8));
    }

}
