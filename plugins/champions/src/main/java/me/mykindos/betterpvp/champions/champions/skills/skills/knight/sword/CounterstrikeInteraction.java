package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Counterstrike (CLANS-305), the skill-specific override of Riposte: Riposte works as its own, and when its channel
 * ends with a parry the knight's axe skill is made ready. Its cooldown resets, or its charges refill
 * ({@link SkillCooldowns#makeReady}).
 * <p>
 * The parry is one of Riposte's background interactions, which marks the channel {@link RiposteInteraction#PARRIED}
 * and so ends it on the next tick; this reads that mark when the channel ends. A channel that fails or is interrupted
 * without a parry makes nothing ready.
 * <p>
 * Only the player with the crystal in their held sword gets this; everyone else's Riposte is Riposte.
 */
public class CounterstrikeInteraction extends WrappingSkillInteraction<Riposte> {

    private final SkillCooldowns cooldowns;

    @AssistedInject
    public CounterstrikeInteraction(@Assisted @NotNull RiposteInteraction riposte, @NotNull SkillCooldowns cooldowns) {
        super(riposte);
        this.cooldowns = cooldowns;
    }

    /** Builds it from what it rewrites. */
    @AssistedFactory
    public interface Factory {
        @NotNull CounterstrikeInteraction create(@NotNull RiposteInteraction riposte);
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        super.end(player, level, context, result);
        if (context.has(RiposteInteraction.PARRIED)) {
            cooldowns.makeReady(player, SkillType.AXE);
        }
    }
}
