package me.mykindos.betterpvp.core.combat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.combat.attack.MeleeAttackChargeListener;
import me.mykindos.betterpvp.core.combat.attack.WeaponAttackSpeedListener;
import me.mykindos.betterpvp.core.combat.click.RightClickListener;
import me.mykindos.betterpvp.core.combat.combatlog.CombatLogListener;
import me.mykindos.betterpvp.core.combat.combatlog.commands.LogoutCommand;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogListener;
import me.mykindos.betterpvp.core.combat.death.DeathListener;
import me.mykindos.betterpvp.core.combat.delay.DamageDelayManager;
import me.mykindos.betterpvp.core.combat.health.HealthListener;
import me.mykindos.betterpvp.core.combat.hitbox.HitboxHandler;
import me.mykindos.betterpvp.core.combat.listeners.CombatStatisticsListener;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.offhand.OffhandListener;
import me.mykindos.betterpvp.core.combat.stats.KillEventListener;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatLeaderboard;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatListener;
import me.mykindos.betterpvp.core.combat.throwables.listeners.ThrowableItemListener;
import me.mykindos.betterpvp.core.combat.weapon.listeners.WeaponListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Damage from start to finish: melee charge and crits, hitboxes, damage logs, deaths and kills, combat logging,
 * throwables, weapons and the offhand, and the combat statistics that come out of it.
 */
public final class CombatFeature extends BaseFeature {

    @Inject
    CombatFeature(DamageEventProcessor damageEventProcessor,
            MeleeAttackChargeListener meleeAttackChargeListener,
            WeaponAttackSpeedListener weaponAttackSpeedListener,
            RightClickListener rightClickListener,
            HitboxHandler hitboxHandler,
            HealthListener healthListener,
            DamageLogListener damageLogListener,
            DeathListener deathListener,
            KillEventListener killEventListener,
            CombatLogListener combatLogListener,
            CombatStatisticsListener combatStatisticsListener,
            GlobalCombatListener globalCombatListener,
            ThrowableItemListener throwableItemListener,
            WeaponListener weaponListener,
            OffhandListener offhandListener,
            LogoutCommand logout,
            GlobalCombatLeaderboard leaderboard,
            DamageDelayManager delays) {
        listen(damageEventProcessor, meleeAttackChargeListener, weaponAttackSpeedListener,
                rightClickListener, hitboxHandler, healthListener, damageLogListener, deathListener, killEventListener,
                combatLogListener, combatStatisticsListener, globalCombatListener, throwableItemListener,
                weaponListener, offhandListener);
        tick(delays);
        command(logout);
        provide().leaderboards(leaderboard);
    }
}
