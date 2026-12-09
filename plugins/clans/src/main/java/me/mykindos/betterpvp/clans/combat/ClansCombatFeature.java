package me.mykindos.betterpvp.clans.combat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * What clan relations change in combat: dominance from kills, who skills may hit, and combat tagging.
 */
public final class ClansCombatFeature extends BaseFeature {

    @Inject
    ClansCombatFeature(ClansKillListener kills, ClansSkillListener skills, CombatTagListener combatTag) {
        listen(kills, skills);
        tick(combatTag);
    }
}
