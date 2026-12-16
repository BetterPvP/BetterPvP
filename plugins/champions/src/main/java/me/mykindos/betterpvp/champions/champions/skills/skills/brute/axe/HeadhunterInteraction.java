package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.UUID;

/**
 * Headhunter (CLANS-300), the skill-specific override of Skullsplitter: the axe cleaves through enemies, so it can hit
 * {@code enemies} of them in a row at full damage, and once one throw has hit that many, Skullsplitter's cooldown
 * resets.
 * <p>
 * The throw is Skullsplitter's own, on the shared projectile path, with the use's modifiers changed: enough pierces
 * to reach {@code enemies}, and a shared set of hits that counts the enemies the throw has hit, whichever of its
 * axes, pierce or chain hit them.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Skullsplitter is Skullsplitter.
 */
public class HeadhunterInteraction extends WrappingSkillInteraction<Skullsplitter> {

    private final SkullsplitterInteraction skullsplitter;
    private final SkillCooldowns cooldowns;
    @Getter
    private final int enemies;

    @AssistedInject
    public HeadhunterInteraction(@Assisted @NotNull SkullsplitterInteraction skullsplitter,
                                 @NotNull SkillCooldowns cooldowns, @Assisted int enemies) {
        super(skullsplitter);
        this.skullsplitter = skullsplitter;
        this.cooldowns = cooldowns;
        this.enemies = Math.max(1, enemies);
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull HeadhunterInteraction create(@NotNull SkullsplitterInteraction skullsplitter, int enemies);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return skullsplitter.fire(player, level, context, skullsplitter.aim(player),
                modifiers -> headhunt(player, modifiers));
    }

    /**
     * @return {@code modifiers} for a cleaving throw by {@code player}: pierces up to {@link #enemies}, and hits
     * counted towards the reset
     */
    ProjectileModifiers headhunt(@NotNull Player player, @NotNull ProjectileModifiers modifiers) {
        final CountedHits hits = new CountedHits(enemies, () -> cooldowns.reset(player, skill));
        if (modifiers.sharedHits() != null) {
            hits.addAll(modifiers.sharedHits());
        }
        return new ProjectileModifiers(modifiers.count(), modifiers.spread(), modifiers.damageMultiplier(),
                Math.max(modifiers.pierces(), enemies - 1), modifiers.pierceDamage(), modifiers.chains(),
                modifiers.chainRange(), modifiers.chainStrength(), hits);
    }

    /**
     * The enemies one throw has hit, which runs {@code reached} once, when the count reaches {@code needed}.
     */
    static final class CountedHits extends HashSet<UUID> {

        private final int needed;
        private final transient Runnable reached;
        private boolean done;

        CountedHits(int needed, Runnable reached) {
            this.needed = needed;
            this.reached = reached;
        }

        @Override
        public boolean add(UUID uuid) {
            final boolean added = super.add(uuid);
            if (added && !done && size() >= needed) {
                done = true;
                reached.run();
            }
            return added;
        }
    }
}
