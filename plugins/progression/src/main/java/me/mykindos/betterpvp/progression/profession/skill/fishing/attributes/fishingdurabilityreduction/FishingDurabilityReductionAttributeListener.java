package me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingdurabilityreduction;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemDamageEvent;

@Singleton
public class FishingDurabilityReductionAttributeListener implements Listener {

    private final FishingDurabilityReductionAttribute attribute;

    @Inject
    public FishingDurabilityReductionAttributeListener(FishingDurabilityReductionAttribute attribute) {
        this.attribute = attribute;
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        if (event.getItem().getType() != Material.FISHING_ROD) return;

        Player player = event.getPlayer();
        double bonus = attribute.getDurabilityReductionBonus(player);
        if (bonus <= 0) return;

        int reduced = (int) Math.max(0, event.getDamage() * (1 - bonus));
        event.setDamage(reduced);
    }
}
