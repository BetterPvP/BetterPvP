package me.mykindos.betterpvp.clans.tips.tips;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanClaimRules;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.tips.ClanTip;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.tips.types.ISuggestCommand;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@CustomLog
@Singleton
public class ClanClaimTip extends ClanTip implements ISuggestCommand {

    private final ClanManager clanManager;
    private final ClanClaimRules claims;

    @Inject
    ClanClaimTip(Clans clans, ClanManager clanManager, ClanClaimRules claims) {
        super(clans, 1, 2);
        this.clanManager = clanManager;
        setComponent(generateComponent());
        this.claims = claims;
    }

    @Override
    public String getName() {
        return "clanclaim";
    }

    @Override
    public Component generateComponent() {
        Component suggestComponent = suggestCommand("/c claim", "/c claim");
        return Translations.component("clans.tip.claim", suggestComponent).colorIfAbsent(NamedTextColor.GRAY);
    }

    @Override
    public boolean isValid(Player player, Clan clan) {
        if (clan == null) {
            return false;
        }
        return clan.getAdminsAsPlayers().contains(player) && (clan.getTerritory().size() < claims.getMaximumClaimsForClan(clan));
    }
}
