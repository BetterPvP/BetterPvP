package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Levitating Shot, on left click with a bow: the next arrow lifts the first target it hits. On the shared projectile
 * path for prepared arrows, so Multishot, Pierce and Chain carry the levitation to more targets. The duration goes
 * through the stat lookup.
 */
@Singleton
public class LevitatingShotInteraction extends PreparedArrowSkillInteraction<LevitatingShot> {

    private final EffectManager effects;

    @Inject
    LevitatingShotInteraction(LevitatingShot skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                              EffectManager effects) {
        super(skill, levels, costs, arrows);
        this.effects = effects;
    }

    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
        effects.addEffect(target, caster, EffectTypes.LEVITATION, skill.getLevitationStrength(),
                (int) (skill.stat(caster, SkillStat.DURATION, skill.getDuration(level)) * 1000));
        final Component name = skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
        UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), name);
        UtilMessage.message(target, skill.getClassType().getDisplayName(), "champions.skill.hit-by-alt",
                Component.text(caster.getName(), NamedTextColor.YELLOW), name);
    }

    @Override
    protected void trail(@NotNull Location location) {
        new ParticleBuilder(Particle.ENCHANT)
                .location(location)
                .count(3)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }
}
