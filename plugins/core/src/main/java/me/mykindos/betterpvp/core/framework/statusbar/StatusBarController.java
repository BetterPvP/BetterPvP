package me.mykindos.betterpvp.core.framework.statusbar;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Setter;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import org.bukkit.entity.Player;

import java.util.function.Function;

@Singleton
public class StatusBarController {

    private final EntityHealthService healthService;
    private final EnergyService energyService;
    private final CombatFeaturesService combatFeaturesService;
    private final EffectManager effectManager;
    /** Set by the plugin that has skills. Without one the frame has no skill slots. */
    @Setter
    private volatile Function<Player, SkillSlots> skills = player -> SkillSlots.NONE;

    @Inject
    StatusBarController(EntityHealthService healthService, EnergyService energyService,
                        CombatFeaturesService combatFeaturesService, EffectManager effectManager) {
        this.healthService = healthService;
        this.energyService = energyService;
        this.combatFeaturesService = combatFeaturesService;
        this.effectManager = effectManager;
    }

    public void setup(Gamer gamer) {
        gamer.setActionBar(new StatusBar(healthService, energyService, combatFeaturesService, effectManager,
                player -> skills.apply(player)));
    }

}
