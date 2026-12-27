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
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

/**
 * Toxic Arrow, on left click with a bow: the next arrow poisons the first target it hits. On the shared projectile
 * path for prepared arrows.
 */
@Singleton
public class ToxicArrowInteraction extends PreparedArrowSkillInteraction<ToxicArrow> {

    private final EffectManager effects;

    @Inject
    ToxicArrowInteraction(ToxicArrow skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                        EffectManager effects) {
        super(skill, levels, costs, arrows);
        this.effects = effects;
    }

    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
        effects.addEffect(target, EffectTypes.POISON, skill.getPoisonStrength(), (long) (skill.getDuration(level) * 1000L));
        UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), levelled(level));
        if (target instanceof Player damagee) {
            UtilMessage.message(damagee, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                    Component.text(caster.getName(), NamedTextColor.YELLOW), levelled(level));
        }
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
                .offset(0.4, 1.0, 0.4)
                .speed(1.0)
                .receivers(60)
                .data(Color.GREEN)
                .spawn();
    }

    private Component levelled(int level) {
        return skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
    }
}
