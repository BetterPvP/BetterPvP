package me.mykindos.betterpvp.clans.clans.events;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.core.framework.events.CustomEvent;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A player on this server lost their place in a clan through another server, such as a kick, which already ran its
 * {@link ClanKickMemberEvent}. Fired once this server has taken them off the clan.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
public class ClanMemberRemovedElsewhereEvent extends CustomEvent {

    private final @NotNull Clan clan;
    private final @NotNull Player player;

    public ClanMemberRemovedElsewhereEvent(@NotNull Clan clan, @NotNull Player player) {
        this.clan = clan;
        this.player = player;
    }
}
