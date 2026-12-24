package me.mykindos.betterpvp.clans.world.camp.hall;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.SettlerBoatEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.ChatIcon;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Tells a camp's online members when settlers arrive at the Dock.
 */
@Singleton
public class SettlerNotices implements Listener {

    private final ClanManager clanManager;

    @Inject
    SettlerNotices(@NotNull ClanManager clanManager) {
        this.clanManager = clanManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBoat(@NotNull SettlerBoatEvent event) {
        tell(event.getSite(), ChatIcon.NEWS.line(Translations.component(event.isMilestone()
                ? "clans.settler.recruit.milestone_arrived" : "clans.settler.recruit.boat_arrived")
                .color(NamedTextColor.YELLOW)));
    }

    private void tell(@NotNull SiteKey site, @NotNull Component message) {
        if (!site.getSiteId().equals(Camps.SITE_ID)) {
            return;
        }
        clanManager.getClanById(site.getOwnerId()).ifPresent(clan -> clan.getMembers().forEach(member -> {
            final Player player = Bukkit.getPlayer(member.getUuid());
            if (player != null) {
                UtilMessage.plain(player, message);
            }
        }));
    }
}
