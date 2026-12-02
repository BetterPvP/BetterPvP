package me.mykindos.betterpvp.core.tips;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.coretips.CoreTipListener;
import me.mykindos.betterpvp.core.coretips.tips.CraftingTip;
import me.mykindos.betterpvp.core.coretips.tips.TipsTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.BleedTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.PoisonTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.SlownessTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.SpeedTip;
import me.mykindos.betterpvp.core.coretips.tips.effects.StrengthTip;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.tips.commands.SendTipCommand;
import me.mykindos.betterpvp.core.tips.commands.TipCommand;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Sending players a tip every so often, core's own tips, and the commands that ask for one.
 */
public final class TipsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final Tip[] tips;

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
        this.listeners = List.of(tipListener, coreTipListener);
        this.commands = List.of(tipCommand, sendTipCommand);
        this.tips = new Tip[]{craftingTip, tipsTip, bleedTip, poisonTip, slownessTip, speedTip, strengthTip};
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().tips(tips).build();
    }
}
