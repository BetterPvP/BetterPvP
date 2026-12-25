package me.mykindos.betterpvp.clans.world.camp.hall;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.AccessLevel;
import lombok.Getter;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.menu.StructureMenus;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.CrewMenus;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerCards;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.CampProsperity;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.CampRecruitment;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.RecruitConfig;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.clans.world.camp.upgrade.Harbourmaster;
import me.mykindos.betterpvp.clans.world.camp.upgrade.GuestQuarters;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.ConstructionResult;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Opens the Great Hall's menus, all reached from the Steward: the Great Hall menu of {@link HallScreens}, and the
 * inventory hub with the settlers, the hiring board, the crews, the construction menu, upgrades and the camp's
 * permissions.
 */
@Singleton
@Getter(AccessLevel.PACKAGE)
public class HallMenus {

    private final ClanManager clanManager;
    private final CampPermissions permissions;
    private final CampStructures structures;
    private final ConstructionService construction;
    private final ConstructionChecks checks;
    private final StructureStatusTracker tracker;
    private final StructureCatalogue catalogue;
    private final BlueprintSessions blueprints;
    private final CrewMenus crews;
    private final SettlerService settlers;
    private final SettlerCards cards;
    private final CampRecruitment recruitment;
    private final RecruitConfig recruitConfig;
    private final CampProsperity prosperity;
    private final CampStore store;
    private final CampUpgrades upgrades;
    private final StructureMenus structureMenus;
    private final Harbourmaster harbourmaster;
    private final GuestQuarters guestQuarters;
    private final HallScreens screens;

    @Inject
    HallMenus(@NotNull ClanManager clanManager,
              @NotNull CampPermissions permissions, @NotNull CampStructures structures,
              @NotNull ConstructionService construction, @NotNull ConstructionChecks checks,
              @NotNull StructureStatusTracker tracker, @NotNull StructureCatalogue catalogue,
              @NotNull BlueprintSessions blueprints, @NotNull CrewMenus crews, @NotNull SettlerService settlers,
              @NotNull SettlerCards cards,
              @NotNull CampRecruitment recruitment,
              @NotNull RecruitConfig recruitConfig, @NotNull CampProsperity prosperity, @NotNull CampStore store, @NotNull CampUpgrades upgrades,
              @NotNull StructureMenus structureMenus, @NotNull Harbourmaster harbourmaster,
              @NotNull GuestQuarters guestQuarters, @NotNull HallScreens screens) {
        this.clanManager = clanManager;
        this.permissions = permissions;
        this.structures = structures;
        this.construction = construction;
        this.checks = checks;
        this.tracker = tracker;
        this.catalogue = catalogue;
        this.blueprints = blueprints;
        this.crews = crews;
        this.settlers = settlers;
        this.cards = cards;
        this.recruitment = recruitment;
        this.recruitConfig = recruitConfig;
        this.prosperity = prosperity;
        this.store = store;
        this.upgrades = upgrades;
        this.structureMenus = structureMenus;
        this.harbourmaster = harbourmaster;
        this.guestQuarters = guestQuarters;
        this.screens = screens;
    }

    /**
     * The Great Hall menu for camp {@code key}, for members of its clan only. A sneaking player gets the inventory hub,
     * which leads to what the menu has no page for: hiring, crews, upgrades and permissions.
     */
    public void openHub(@NotNull Player player, @NotNull SiteKey key) {
        final boolean member = clanManager.getClanById(key.getOwnerId())
                .flatMap(clan -> clan.getMemberByUUID(player.getUniqueId()))
                .isPresent();
        if (!member) {
            refuse(player, "clans.camp.hall.members_only");
            return;
        }
        if (player.isSneaking()) {
            new GreatHallMenu(this, player, key).show(player);
        } else {
            screens.openStart(player, key);
        }
    }

    boolean isLeader(@NotNull Player player, @NotNull SiteKey key) {
        return clanManager.getClanById(key.getOwnerId())
                .flatMap(clan -> clan.getMemberByUUID(player.getUniqueId()))
                .map(member -> member.getRank() == ClanMember.MemberRank.LEADER)
                .orElse(false);
    }

    void tell(@NotNull Player player, @NotNull Component message) {
        UtilMessage.plain(player, message);
    }

    /** Tells the player why something was refused, in red. */
    void refuse(@NotNull Player player, @NotNull String key, @NotNull ComponentLike... args) {
        UtilMessage.plain(player, ConstructionResult.reason(key, args));
    }

    /** Tells the player what they just did, in green. */
    void confirm(@NotNull Player player, @NotNull String key, @NotNull ComponentLike... args) {
        UtilMessage.plain(player, Translations.component(key, args).color(NamedTextColor.GREEN));
    }
}
