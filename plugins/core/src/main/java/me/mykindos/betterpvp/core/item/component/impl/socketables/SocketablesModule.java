package me.mykindos.betterpvp.core.item.component.impl.socketables;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.core.item.component.impl.socketables.augments.RecoilAugment;
import me.mykindos.betterpvp.core.item.component.impl.socketables.augments.RecoilAugmentItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.diamond.DiamondGem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.diamond.DiamondGemHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.diamond.DiamondGemItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.emerald.EmeraldGem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.emerald.EmeraldGemHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.emerald.EmeraldGemItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.ruby.RubyGem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.ruby.RubyGemItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.sapphire.SapphireGem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.sapphire.SapphireGemHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.sapphire.SapphireGemItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.attraction.AttractionRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.attraction.AttractionRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.attraction.AttractionRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.brutality.BrutalityRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.brutality.BrutalityRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.brutality.BrutalityRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.detonation.DetonationRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.detonation.DetonationRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.detonation.DetonationRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.essence.EssenceRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.essence.EssenceRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.essence.EssenceRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.ferocity.FerocityRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.ferocity.FerocityRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.ferocity.FerocityRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.flameguard.FlameguardRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.flameguard.FlameguardRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.flameguard.FlameguardRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.forestwright.ForestwrightRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.forestwright.ForestwrightRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.forestwright.ForestwrightRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.greed.GreedRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.greed.GreedRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.greed.GreedRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.hookmaster.HookmasterRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.hookmaster.HookmasterRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.hookmaster.HookmasterRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.momentum.MomentumRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.momentum.MomentumRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.momentum.MomentumRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.moonseer.MoonseerRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.moonseer.MoonseerRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.moonseer.MoonseerRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.recovery.RecoveryRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.recovery.RecoveryRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.recovery.RecoveryRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.scorching.ScorchingRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.scorching.ScorchingRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.scorching.ScorchingRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.slayer.SlayerRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.slayer.SlayerRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.slayer.SlayerRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.stonecaller.StonecallerRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.stonecaller.StonecallerRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.stonecaller.StonecallerRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.unbreaking.UnbreakingRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.unbreaking.UnbreakingRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.unbreaking.UnbreakingRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.vampirism.VampirismRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.vampirism.VampirismRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.vampirism.VampirismRuneItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.wanderer.WandererRune;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.wanderer.WandererRuneHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.wanderer.WandererRuneItem;
import org.bukkit.event.Listener;

import java.util.Set;

/**
 * Every rune and gem, its item and its handler. A new socketable is added here, and {@code SocketablesModuleTest}
 * fails until it is.
 */
@Module
public interface SocketablesModule {

    @Provides
    @ElementsIntoSet
    static Set<Socketable> socketables(DiamondGem diamondGem, EmeraldGem emeraldGem, RubyGem rubyGem,
                                       SapphireGem sapphireGem, AttractionRune attractionRune,
                                       BrutalityRune brutalityRune, DetonationRune detonationRune,
                                       EssenceRune essenceRune, FerocityRune ferocityRune,
                                       FlameguardRune flameguardRune, ForestwrightRune forestwrightRune,
                                       GreedRune greedRune, HookmasterRune hookmasterRune, MomentumRune momentumRune,
                                       MoonseerRune moonseerRune, RecoveryRune recoveryRune,
                                       ScorchingRune scorchingRune, SlayerRune slayerRune,
                                       StonecallerRune stonecallerRune, UnbreakingRune unbreakingRune,
                                       VampirismRune vampirismRune, WandererRune wandererRune,
                                       RecoilAugment recoilAugment) {
        return Set.of(diamondGem, emeraldGem, rubyGem, sapphireGem, attractionRune, brutalityRune, detonationRune,
                essenceRune, ferocityRune, flameguardRune, forestwrightRune, greedRune, hookmasterRune, momentumRune,
                moonseerRune, recoveryRune, scorchingRune, slayerRune, stonecallerRune, unbreakingRune, vampirismRune,
                wandererRune, recoilAugment);
    }

    @Provides
    @ElementsIntoSet
    static Set<SocketableItem> items(DiamondGemItem diamondGemItem, EmeraldGemItem emeraldGemItem,
                                     RubyGemItem rubyGemItem, SapphireGemItem sapphireGemItem,
                                     AttractionRuneItem attractionRuneItem, BrutalityRuneItem brutalityRuneItem,
                                     DetonationRuneItem detonationRuneItem, EssenceRuneItem essenceRuneItem,
                                     FerocityRuneItem ferocityRuneItem, FlameguardRuneItem flameguardRuneItem,
                                     ForestwrightRuneItem forestwrightRuneItem, GreedRuneItem greedRuneItem,
                                     HookmasterRuneItem hookmasterRuneItem, MomentumRuneItem momentumRuneItem,
                                     MoonseerRuneItem moonseerRuneItem, RecoveryRuneItem recoveryRuneItem,
                                     ScorchingRuneItem scorchingRuneItem, SlayerRuneItem slayerRuneItem,
                                     StonecallerRuneItem stonecallerRuneItem, UnbreakingRuneItem unbreakingRuneItem,
                                     VampirismRuneItem vampirismRuneItem, WandererRuneItem wandererRuneItem,
                                     RecoilAugmentItem recoilAugmentItem) {
        return Set.of(diamondGemItem, emeraldGemItem, rubyGemItem, sapphireGemItem, attractionRuneItem,
                brutalityRuneItem, detonationRuneItem, essenceRuneItem, ferocityRuneItem, flameguardRuneItem,
                forestwrightRuneItem, greedRuneItem, hookmasterRuneItem, momentumRuneItem, moonseerRuneItem,
                recoveryRuneItem, scorchingRuneItem, slayerRuneItem, stonecallerRuneItem, unbreakingRuneItem,
                vampirismRuneItem, wandererRuneItem, recoilAugmentItem);
    }

    @Provides
    @ElementsIntoSet
    @SocketableHandlers
    static Set<Listener> handlers(DiamondGemHandler diamondGemHandler, EmeraldGemHandler emeraldGemHandler,
                                  SapphireGemHandler sapphireGemHandler, AttractionRuneHandler attractionRuneHandler,
                                  BrutalityRuneHandler brutalityRuneHandler,
                                  DetonationRuneHandler detonationRuneHandler, EssenceRuneHandler essenceRuneHandler,
                                  FerocityRuneHandler ferocityRuneHandler, FlameguardRuneHandler flameguardRuneHandler,
                                  ForestwrightRuneHandler forestwrightRuneHandler, GreedRuneHandler greedRuneHandler,
                                  HookmasterRuneHandler hookmasterRuneHandler, MomentumRuneHandler momentumRuneHandler,
                                  MoonseerRuneHandler moonseerRuneHandler, RecoveryRuneHandler recoveryRuneHandler,
                                  ScorchingRuneHandler scorchingRuneHandler, SlayerRuneHandler slayerRuneHandler,
                                  StonecallerRuneHandler stonecallerRuneHandler,
                                  UnbreakingRuneHandler unbreakingRuneHandler,
                                  VampirismRuneHandler vampirismRuneHandler, WandererRuneHandler wandererRuneHandler) {
        return Set.of(diamondGemHandler, emeraldGemHandler, sapphireGemHandler, attractionRuneHandler,
                brutalityRuneHandler, detonationRuneHandler, essenceRuneHandler, ferocityRuneHandler,
                flameguardRuneHandler, forestwrightRuneHandler, greedRuneHandler, hookmasterRuneHandler,
                momentumRuneHandler, moonseerRuneHandler, recoveryRuneHandler, scorchingRuneHandler, slayerRuneHandler,
                stonecallerRuneHandler, unbreakingRuneHandler, vampirismRuneHandler, wandererRuneHandler);
    }

}
