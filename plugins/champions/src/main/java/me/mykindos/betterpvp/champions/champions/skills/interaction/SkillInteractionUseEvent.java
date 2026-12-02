package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import org.bukkit.entity.Player;

/**
 * Spike (CLANS-225): the use event an interaction-driven skill fires before it runs. It is a
 * {@link PlayerUseSkillEvent}, so every existing gate still applies: disabled skills, slowness, silence and stun,
 * clan safe zones, game and CTF rules. {@code SkillListener} skips its cost and activate steps for it, because the
 * interaction does those itself.
 */
public class SkillInteractionUseEvent extends PlayerUseSkillEvent {

    public SkillInteractionUseEvent(Player player, IChampionsSkill skill, int level) {
        super(player, skill, level);
    }
}
