package me.mykindos.betterpvp.clans.tips;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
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
import me.mykindos.betterpvp.core.tips.Tip;

/**
 * The clan tips, one binding each.
 */
@Module
public interface ClanTipsModule {

    @Binds @IntoSet Tip clanBankRaidedTip(ClanBankRaidedTip tip);
    @Binds @IntoSet Tip clanClaimTip(ClanClaimTip tip);
    @Binds @IntoSet Tip clanCoreTip(ClanCoreTip tip);
    @Binds @IntoSet Tip clanCreateTip(ClanCreateTip tip);
    @Binds @IntoSet Tip clanDoorTip(ClanDoorTip tip);
    @Binds @IntoSet Tip clanEnergyFieldsTip(ClanEnergyFieldsTip tip);
    @Binds @IntoSet Tip clanEnergyTip(ClanEnergyTip tip);
    @Binds @IntoSet Tip clanHelpTip(ClanHelpTip tip);
    @Binds @IntoSet Tip clanInviteTip(ClanInviteTip tip);
    @Binds @IntoSet Tip clanPillageTip(ClanPillageTip tip);
    @Binds @IntoSet Tip clanSetHomeTip(ClanSetHomeTip tip);
    @Binds @IntoSet Tip clanStuckTip(ClanStuckTip tip);
    @Binds @IntoSet Tip clanUnclaimTip(ClanUnclaimTip tip);
    @Binds @IntoSet Tip clanWaterBlockTip(ClanWaterBlockTip tip);

}
