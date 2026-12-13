package me.mykindos.betterpvp.core.tips;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.coretips.CoreTipListener;
import me.mykindos.betterpvp.core.coretips.tips.CraftingTip;
import me.mykindos.betterpvp.core.coretips.tips.TipsTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.BleedTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.PoisonTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.SlownessTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.SpeedTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.StrengthTip;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.tips.commands.SendTipCommand;
import me.mykindos.betterpvp.core.tips.commands.TipCommand;

/**
 * Sending players a tip every so often, core's own tips, and the commands that ask for one.
 */
public final class TipsFeature extends BaseFeature {

    @Inject
    TipsFeature(TipListener tipListener,
            CoreTipListener coreTipListener,
            TipCommand tipCommand,
            SendTipCommand sendTipCommand,
            CraftingTip craftingTip,
            TipsTip tipsTip,
            BleedTip bleedTip,
            PoisonTip poisonTip,
            SlownessTip slownessTip,
            SpeedTip speedTip,
            StrengthTip strengthTip) {
        listen(tipListener, coreTipListener);
        command(tipCommand, sendTipCommand);
        provide().tips(craftingTip, tipsTip, bleedTip, poisonTip, slownessTip, speedTip, strengthTip);
    }
}
