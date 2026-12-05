package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Volley (CLANS-301), the skill-specific override of Tri-Shot: when one of the volley's own tridents hits an enemy,
 * the ranger gets one more trident to throw.
 * <p>
 * Each of the volley's own tridents gives back one trident at most, on its first hit; a given-back trident gives back
 * nothing, so a volley of three throws six at most. While the volley is still readied, the trident is added to its
 * end. Once it has been thrown and its cooldown runs, a volley of the given-back trident is readied instead, which
 * starts no cooldown when it is thrown.
 * <p>
 * Only the player with the crystal in their held bow gets this; everyone else's Tri-Shot is Tri-Shot.
 */
public class VolleyInteraction extends TriShotInteraction {

    private final ActorStateStore state;

    @AssistedInject
    public VolleyInteraction(@Assisted @NotNull TriShotInteraction triShot, @NotNull SkillLevelService levels,
                             @NotNull SkillCosts costs, @NotNull ActorStateStore state,
                             @NotNull SkillProjectiles projectiles, @NotNull DamageEventProcessor damage) {
        super(triShot.getSkill(), levels, costs, state, projectiles, damage);
        this.state = state;
    }

    /** Builds it from what it rewrites. */
    @AssistedFactory
    public interface Factory {
        @NotNull VolleyInteraction create(@NotNull TriShotInteraction triShot);
    }

    @Override
    protected void tridentLanded(@NotNull Player player, int level, @NotNull Thrown thrown) {
        if (!thrown.takeGiveBack()) {
            return;
        }
        giveBack(player, thrown);
        player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_RETURN, 1.0F, 1.4F);
    }

    /**
     * One more trident for the player: at the end of their readied volley, or as a volley of its own.
     */
    void giveBack(@NotNull Player player, @NotNull Thrown thrown) {
        final TriShot.Volley volley = state.get(player.getUniqueId(), TriShot.VOLLEY).orElse(null);
        if (volley != null) {
            volley.giveBack();
            return;
        }
        state.set(player.getUniqueId(), TriShot.VOLLEY, TriShot.Volley.givenBack(thrown.getModifiers()));
        skill.showVolley(player);
    }
}
