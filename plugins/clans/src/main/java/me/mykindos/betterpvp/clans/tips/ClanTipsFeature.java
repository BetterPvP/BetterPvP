package me.mykindos.betterpvp.clans.tips;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.tips.tips.ClanBankRaidedTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanClaimTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanCoreTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanCreateTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanDoorTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanEnergyFieldsTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanEnergyTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanHelpTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanInviteTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanPillageTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanSetHomeTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanStuckTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanUnclaimTip;
import me.mykindos.betterpvp.clans.tips.tips.ClanWaterBlockTip;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.tips.Tip;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The clan tips, and the listener that offers the ones that fit a player's clan.
 */
public final class ClanTipsFeature implements Feature {

    private final List<Listener> listeners;
    private final Tip[] tips;

    @Inject
    ClanTipsFeature(ClanTipListener tipListener, ClanBankRaidedTip clanBankRaidedTip, ClanClaimTip clanClaimTip,
                    ClanCoreTip clanCoreTip, ClanCreateTip clanCreateTip, ClanDoorTip clanDoorTip,
                    ClanEnergyFieldsTip clanEnergyFieldsTip, ClanEnergyTip clanEnergyTip, ClanHelpTip clanHelpTip,
                    ClanInviteTip clanInviteTip, ClanPillageTip clanPillageTip, ClanSetHomeTip clanSetHomeTip,
                    ClanStuckTip clanStuckTip, ClanUnclaimTip clanUnclaimTip, ClanWaterBlockTip clanWaterBlockTip) {
        this.listeners = List.of(tipListener);
        this.tips = new Tip[]{clanBankRaidedTip, clanClaimTip, clanCoreTip, clanCreateTip, clanDoorTip,
                              clanEnergyFieldsTip, clanEnergyTip, clanHelpTip, clanInviteTip, clanPillageTip,
                              clanSetHomeTip, clanStuckTip, clanUnclaimTip, clanWaterBlockTip};
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().tips(tips).build();
    }

}
