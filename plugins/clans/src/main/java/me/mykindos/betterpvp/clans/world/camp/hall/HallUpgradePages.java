package me.mykindos.betterpvp.clans.world.camp.hall;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.clans.world.camp.upgrade.GreatBell;
import me.mykindos.betterpvp.clans.world.camp.upgrade.ProsperityBreakdown;
import org.jetbrains.annotations.NotNull;

/** Gives the Prosperity breakdown and Great bell their pages, when the plugin starts. */
@Singleton
public class HallUpgradePages {

    @Inject
    HallUpgradePages(@NotNull HallMenus menus, @NotNull CampUpgrades upgrades,
                     @NotNull ProsperityBreakdown breakdown, @NotNull GreatBell bell) {
        upgrades.page(ProsperityBreakdown.ID, (player, camp, structure, previous) ->
                new ProsperityBreakdownMenu(breakdown.factors(camp), previous).show(player));
        upgrades.page(GreatBell.ID, (player, camp, structure, previous) ->
                new GreatBellMenu(menus, bell, camp, structure, previous).show(player));
    }
}
