package me.mykindos.betterpvp.clans.display;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Value;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * What a player in {@link me.mykindos.betterpvp.core.framework.sidebar.SidebarMode#HUD} sees at the top of the screen:
 * the territory they stand in, and the clanmates near them with their health. {@link ClanHudFrame} draws it.
 */
@Singleton
public class ClanHudInfo {

    /** Clanmates further away than this many blocks are left out. */
    private static final double MATE_RANGE = 64;

    private final ClanManager clanManager;
    private final ZoneManager zoneManager;
    private final ClanInfoModel infoModel;

    // The overlay skips its packet when it gets the same instance as last tick, so a view is only drawn when it changes.
    private final Cache<UUID, Drawn> drawn = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofSeconds(30))
            .build();

    @Inject
    ClanHudInfo(ClanManager clanManager, ZoneManager zoneManager, ClanInfoModel infoModel) {
        this.clanManager = clanManager;
        this.zoneManager = zoneManager;
        this.infoModel = infoModel;
    }

    /** @return the name of the boss bar, or null for a player who isn't online */
    public Component render(Gamer gamer) {
        final Player player = gamer.getPlayer();
        if (player == null) {
            return null;
        }

        final ClanInfoModel.Territory territory = infoModel.territory(player, zoneManager.getZone(player));
        final String name = PlainTextComponentSerializer.plainText()
                .serialize(Translations.render(territory.getName(), player.locale()));
        final ClanHudView view = new ClanHudView(name, territory.getRelation(), matesNear(player));

        final Drawn last = drawn.getIfPresent(player.getUniqueId());
        if (last != null && last.getView().equals(view)) {
            return last.getComponent();
        }
        final Component component = ClanHudFrame.draw(view);
        drawn.put(player.getUniqueId(), new Drawn(view, component));
        return component;
    }

    // The nearest ones are picked, but they are listed by name so the rows don't swap while people move.
    private List<ClanHudView.Mate> matesNear(Player player) {
        return clanManager.getClanByPlayer(player).stream()
                .flatMap(clan -> clan.getMembers().stream())
                .map(ClanMember::getPlayer)
                .filter(Objects::nonNull)
                .filter(mate -> mate != player && mate.getWorld() == player.getWorld() && player.canSee(mate))
                .filter(mate -> distanceSquared(player, mate) <= MATE_RANGE * MATE_RANGE)
                .sorted(Comparator.comparingDouble(mate -> distanceSquared(player, mate)))
                .limit(ClanHudFrame.MAX_MATES)
                .sorted(Comparator.comparing(Player::getName))
                .map(mate -> new ClanHudView.Mate(mate.getUniqueId(), mate.getName(), healthPixels(mate)))
                .toList();
    }

    private static double distanceSquared(Player player, Player mate) {
        return mate.getLocation().distanceSquared(player.getLocation());
    }

    private static int healthPixels(Player mate) {
        return (int) Math.ceil(Math.clamp(UtilPlayer.getHealthPercentage(mate), 0, 1) * ClanHudFrame.HEALTH_WIDTH);
    }

    @Value
    private static class Drawn {
        ClanHudView view;
        Component component;
    }
}
