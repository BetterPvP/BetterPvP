package me.mykindos.betterpvp.clans.world.mine;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * The training mine's pickaxe cooldown and kit price, from the {@code trainingmine} section of {@code config.yml}.
 */
@Value
public class TrainingMineConfig {

    int pickaxeCooldownSeconds;
    int setCost;

    public static TrainingMineConfig read(ExtendedYamlConfiguration config) {
        return new TrainingMineConfig(
                config.getOrSaveInt("trainingmine.pickaxe.cooldown-seconds", 300),
                config.getOrSaveInt("trainingmine.trade.cost", 24));
    }

}
