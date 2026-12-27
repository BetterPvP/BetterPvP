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
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Silencing Arrow, on left click with a bow: the next arrow silences the first target it hits. On the shared
 * projectile path for prepared arrows, so Multishot, Pierce and Chain carry the silence to more targets.
 */
@Singleton
public class SilencingArrowInteraction extends PreparedArrowSkillInteraction<SilencingArrow> {

    private final EffectManager effects;

    @Inject
    SilencingArrowInteraction(SilencingArrow skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                        EffectManager effects) {
        super(skill, levels, costs, arrows);
        this.effects = effects;
    }

    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
        effects.addEffect(target, EffectTypes.SILENCE, (long) (skill.getDuration(level)) * 1000L);
        if (effects.hasEffect(target, EffectTypes.IMMUNE)) {
            UtilMessage.message(caster, skill.getClassType().getDisplayName(),
                    "champions.skill.assassin.silencing-arrow.immune",
                    Translations.keyOrText(target.getName()).color(NamedTextColor.GREEN));
            return;
        }
        UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), levelled(level));
        if (target instanceof Player damagee) {
            UtilMessage.message(damagee, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                    Component.text(caster.getName(), NamedTextColor.YELLOW), levelled(level));
        }
    }

    @Override
    protected void trail(@NotNull Location location) {
        new ParticleBuilder(Particle.EFFECT)
                .data(new Particle.Spell(Color.fromRGB(255, 255, 255), 1f))
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }

    private Component levelled(int level) {
        return skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
    }
}
