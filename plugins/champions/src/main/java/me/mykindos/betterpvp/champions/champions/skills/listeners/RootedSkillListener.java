package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Denies {@link SkillTag#MOVEMENT} skills to players under {@link EffectTypes#ROOTED}. The effect itself lives in
 * core and knows nothing about champions, so the skill half of "rooted players cannot reposition" is
 * enforced here.
 */
@Singleton
public class RootedSkillListener implements Listener {

    private final EffectManager effectManager;

    @Inject
    RootedSkillListener(EffectManager effectManager) {
        this.effectManager = effectManager;
    }

    @EventHandler
    public void onUseMovementSkillWhileRooted(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;

        final IChampionsSkill skill = event.getSkill();
        if (!skill.hasSkillTag(SkillTag.MOVEMENT)) return;
        if (skill.ignoreNegativeEffects()) return;

        final Player player = event.getPlayer();
        if (effectManager.hasEffect(player, EffectTypes.ROOTED)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.rooted",
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            event.setCancelled(true);
        }
    }
}
