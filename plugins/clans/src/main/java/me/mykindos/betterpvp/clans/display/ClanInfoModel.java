package me.mykindos.betterpvp.clans.display;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Value;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.clans.zone.ClanZones;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.protection.CampGrounds;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.Zones;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalLong;
import me.mykindos.betterpvp.core.resourcepack.Glyphs;

/**
 * Presentation-neutral source of truth for the clan info readout. Both the scoreboard
 * {@link ClansSidebarListener} and the boss-bar {@link ClanHudInfo} consume this so the
 * non-trivial territory/relation resolution lives in exactly one place.
 */
@Singleton
public class ClanInfoModel {

    private final ClanManager clanManager;
    private final Camps camps;

    @Inject
    ClanInfoModel(ClanManager clanManager, Camps camps) {
        this.clanManager = clanManager;
        this.camps = camps;
    }

    /** The resolved territory display: the icon glyph, the coloured territory name and whose land it is. */
    @Value
    public static class Territory {
        Component emoji;
        Component name;
        /** The owner's relation to the player, or null on nobody's land. */
        @Nullable ClanRelation relation;
    }

    /**
     * Resolves the zone the player is standing in into an icon + coloured name, mirroring the
     * wilderness / safe-zone / clan-territory rules used across the clans UI.
     */
    public Territory territory(Player player, @Nullable Zone zone) {
        final Component emoji;
        final Component territory;
        ClanRelation relation = null;
        if (zone == null || zone.hasTag(Zones.WILDERNESS)) {
            emoji = Glyphs.glyph("floating_island_icon");
            territory = Translations.component("clans.sidebar.wilderness").color(NamedTextColor.GRAY);
        } else if (zone.hasTag(Zones.SAFE)) {
            relation = ClanRelation.SAFE;
            emoji = Glyphs.glyph("shield_icon");
            territory = zone.getDisplayName().applyFallbackStyle(relation.getPrimary());
        } else if (zone.hasTag(ClanZones.TERRITORY) || zone.hasTag(CampGrounds.TAG)) {
            final Clan self = clanManager.getClanByPlayer(player).orElse(null);
            relation = clanManager.getRelation(self, owner(player, zone));

            emoji = switch (relation) {
                case PILLAGE, ENEMY, NEUTRAL -> Glyphs.glyph("sword_icon");
                case SAFE, SELF, ALLY, ALLY_TRUST -> Glyphs.glyph("shield_icon");
            };
            territory = zone.getDisplayName().applyFallbackStyle(relation.getPrimary());
        } else {
            emoji = Glyphs.glyph("floating_island_icon");
            territory = zone.getDisplayName().applyFallbackStyle(NamedTextColor.GRAY);
        }

        return new Territory(emoji, territory, relation);
    }

    private @Nullable Clan owner(Player player, Zone zone) {
        if (!zone.hasTag(CampGrounds.TAG)) {
            return clanManager.getClanByLocation(player.getLocation()).orElse(null);
        }
        final OptionalLong clan = camps.clanOf(player.getWorld());
        return clan.isPresent() ? clanManager.getClanById(clan.getAsLong()).orElse(null) : null;
    }
}
