package me.mykindos.betterpvp.champions.tips.tips.mage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.tips.ChampionsTip;
import me.mykindos.betterpvp.core.components.champions.Role;
import org.bukkit.entity.Player;

@Singleton
public class MageTip extends ChampionsTip {

    @Inject
    MageTip(Champions champions) {
        super(champions, 1, 1, Role.MAGE.getDescriptionComponent());
    }

    @Override
    public String getName() {
        return "magetip";
    }

    @Override
    public boolean isValid(Player player, Role role) {
        return true;
    }
}
