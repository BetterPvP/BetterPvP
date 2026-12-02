package me.mykindos.betterpvp.clans.clans;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * How a clan reads to a player: its hover tooltip, and its allies, enemies and members listed in their relation colours.
 */
@Singleton
public class ClanDescriptions {

    private final ClanManager clanManager;
    private final ClanClaimRules claims;
    private final ClientManager clientManager;
    private final ClanDominance clanDominance;

    @Inject
    ClanDescriptions(ClanManager clanManager, ClanClaimRules claims, ClientManager clientManager,
                     ClanDominance clanDominance) {
        this.clanManager = clanManager;
        this.claims = claims;
        this.clientManager = clientManager;
        this.clanDominance = clanDominance;
    }

    /**
     * Generates a detailed tooltip about a specific clan, including information such as
     * the clan's name, age, territory size, alliances, and members.
     *
     * @param player The player requesting the tooltip.
     * @param target The target clan for which the tooltip is being generated.
     * @return A {@code Component} containing the formatted clan tooltip with detailed information.
     */
    public Component getClanTooltip(Player player, Clan target) {
        Clan clan = clanManager.getClanByPlayer(player).orElse(null);
        var territoryString = target.getTerritory().size() + "/" + claims.getMaximumClaimsForClan(target);

        return Component.text(target.getName() + " Information").color(clanManager.getRelation(clan, target).getPrimary())
                .appendNewline()
                .append(Component.text(" Age: ").color(NamedTextColor.WHITE).append(UtilMessage.getMiniMessage("<yellow>%s", target.getAge())))
                .appendNewline()
                .append(Component.text(" Territory: ").color(NamedTextColor.WHITE).append(UtilMessage.getMiniMessage("<yellow>%s", territoryString)))
                .appendNewline()
                .append(Component.text(" Allies: ").color(NamedTextColor.WHITE).append(UtilMessage.getMiniMessage(getAllianceList(player, target))))
                .appendNewline()
                //.append(Component.text(" Enemies: ").color(NamedTextColor.WHITE).append(UtilMessage.getMiniMessage(getEnemyList(player, target))))
                //.appendNewline()
                .append(Component.text(" Members: ").color(NamedTextColor.WHITE).append(UtilMessage.getMiniMessage("%s", getMembersList(target))));
    }

    /**
     * Retrieves a formatted list of alliance names for the specified clan.
     * The list includes the names of allied clans along with their primary mini color.
     *
     * @param player The player whose clan context is used to determine relationships.
     * @param clan   The clan for which the alliance list is being generated.
     * @return A formatted string containing the names of allied clans. If there are no alliances, an empty string is returned.
     */
    public String getAllianceList(Player player, Clan clan) {
        Clan playerClan = clanManager.getClanByPlayer(player).orElse(null);
        List<String> allies = new ArrayList<>();

        if (!clan.getAlliances().isEmpty()) {
            for (ClanAlliance enemy : clan.getAlliances()) {
                ClanRelation relation = clanManager.getRelation(playerClan, enemy.getClan());
                allies.add(relation.getPrimaryMiniColor() + enemy.getClan().getName());
            }
        }
        return String.join("<gray>, ", allies);
    }

    /**
     * Retrieves and formats a list of enemy clans for the specified player's clan.
     *
     * @param player the player for whom the enemy list is being generated
     * @param clan the clan whose enemies are being listed
     * @return a formatted string containing the names of enemy clans, separated by commas
     */
    public String getEnemyList(Player player, Clan clan) {
        Clan playerClan = clanManager.getClanByPlayer(player).orElse(null);
        List<String> enemies = new ArrayList<>();

        if (!clan.getEnemies().isEmpty()) {
            for (ClanEnemy enemy : clan.getEnemies()) {
                ClanRelation relation = clanManager.getRelation(playerClan, enemy.getClan());
                enemies.add(relation.getPrimaryMiniColor() + enemy.getClan().getName());
            }
        }
        return String.join("<gray>, ", enemies);
    }

    /**
     * Generates a formatted string representation of the enemies of a specified clan, including their dominance-related information.
     *
     * @param player the player for whom the enemy list is being generated; used to determine the player's clan and its relation to enemy clans.
     * @param clan the clan whose enemies are to be listed.
     * @return a formatted string of the enemy list, including each enemy's display color and dominance information.
     */
    public String getEnemyListDom(Player player, Clan clan) {
        Clan playerClan = clanManager.getClanByPlayer(player).orElse(null);
        List<String> enemies = new ArrayList<>();

        if (!clan.getEnemies().isEmpty()) {
            for (ClanEnemy enemy : clan.getEnemies()) {
                ClanRelation relation = clanManager.getRelation(playerClan, enemy.getClan());
                enemies.add((relation.getPrimaryMiniColor() + enemy.getClan().getName() + " "
                        + clanDominance.getDominanceString(clan, enemy.getClan())).trim());
            }
        }
        return String.join("<gray>, ", enemies);
    }

    /**
     * Generates a formatted string containing the list of members in a given clan.
     * Each member string includes their role icon, online status, and a formatted display name.
     *
     * @param clan the clan whose members are to be listed
     * @return a formatted string representing the list of clan members, or an empty string if there are no members
     */
    public String getMembersList(Clan clan) {
        StringBuilder membersString = new StringBuilder();
        if (clan.getMembers() != null && !clan.getMembers().isEmpty()) {
            for (ClanMember member : clan.getMembers()) {

                    membersString.append(!membersString.isEmpty() ? "<gray>, " : "").append("<yellow>")
                            .append(member.getRoleIcon())
                            .append(UtilFormat.getOnlineStatus(member.getUuid()))
                            .append(UtilFormat.spoofNameForLunar(member.getClientName()));

            }
        }
        return membersString.toString();
    }
}
