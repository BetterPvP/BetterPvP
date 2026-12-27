package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Random;

/**
 * Smoke Arrow, on left click with a bow: the next arrow blinds and slows the first target it hits, in a puff of
 * smoke. On the shared projectile path for prepared arrows.
 */
@Singleton
public class SmokeArrowInteraction extends PreparedArrowSkillInteraction<SmokeArrow> {

    private final EffectManager effects;

    @Inject
    SmokeArrowInteraction(SmokeArrow skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                        EffectManager effects) {
        super(skill, levels, costs, arrows);
        this.effects = effects;
    }

    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
        final int duration = (int) (skill.getEffectDuration(level) * 1000L);
        effects.addEffect(target, caster, EffectTypes.BLINDNESS, 1, duration);
        effects.addEffect(target, caster, EffectTypes.SLOWNESS, skill.getSlownessStrength(), duration);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2.5F, 2.0F);

        new ParticleBuilder(Particle.EXPLOSION)
                .location(target.getLocation())
                .count(1)
                .receivers(60)
                .spawn();

        UtilMessage.message(target, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                Component.text(caster.getName(), NamedTextColor.YELLOW), levelled(level));
        UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), levelled(level));
    }

    @Override
    protected @NotNull InteractionResult fired(@NotNull Player player, int level, @NotNull InteractionContext context,
                                               @NotNull List<Arrow> launched) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.smoke-arrow.fired",
                skill.getDisplayName().color(NamedTextColor.GREEN));
        return InteractionResult.Success.ADVANCE;
    }

    @Override
    protected void trail(@NotNull Location location) {
        final Random random = UtilMath.RANDOM;
        final double spread = 0.1;
        final Location particleLocation = location.clone().add((random.nextDouble() - 0.5) * spread,
                (random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * spread);

        new ParticleBuilder(Particle.ENTITY_EFFECT)
                .location(particleLocation)
                .count(0)
                .offset(0.2, 0.2, 0.2)
                .speed(1.0)
                .receivers(60)
                .data(Color.GRAY)
                .spawn();
    }

    private Component levelled(int level) {
        return skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
    }
}
