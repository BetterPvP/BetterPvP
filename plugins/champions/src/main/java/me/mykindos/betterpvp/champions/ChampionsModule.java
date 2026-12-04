package me.mykindos.betterpvp.champions;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.achievements.AchievementsFeature;
import me.mykindos.betterpvp.champions.champions.builds.BuildsFeature;
import me.mykindos.betterpvp.champions.champions.commands.KitConfig;
import me.mykindos.betterpvp.champions.champions.roles.RolesFeature;
import me.mykindos.betterpvp.champions.champions.skills.SkillDisplayConfig;
import me.mykindos.betterpvp.champions.champions.skills.SkillsFeature;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionModule;
import me.mykindos.betterpvp.champions.item.augment.SkillOverrideModule;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageOverrides;
import me.mykindos.betterpvp.champions.item.augment.override.GenericOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.global.GlobalInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockOverrides;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelModule;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModule;
import me.mykindos.betterpvp.champions.combat.ChampionsCombatConfig;
import me.mykindos.betterpvp.champions.combat.CombatFeature;
import me.mykindos.betterpvp.champions.commands.AdminFeature;
import me.mykindos.betterpvp.champions.item.ArmorFeature;
import me.mykindos.betterpvp.champions.item.KatanaFeature;
import me.mykindos.betterpvp.champions.item.LegendsFeature;
import me.mykindos.betterpvp.champions.item.SuppliesFeature;
import me.mykindos.betterpvp.champions.item.WeaponsFeature;
import me.mykindos.betterpvp.champions.item.augment.AugmentStatModule;
import me.mykindos.betterpvp.champions.item.augment.AugmentsFeature;
import me.mykindos.betterpvp.champions.settings.SettingsFeature;
import me.mykindos.betterpvp.champions.stats.StatsFeature;
import me.mykindos.betterpvp.champions.tips.TipsFeature;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * The features of the Champions plugin and its typed configs. Each feature is built only on servers it runs on.
 */
@Module(includes = {SkillLevelModule.class, SkillStatModule.class, SkillInteractionModule.class,
        SkillOverrideModule.class, AssassinInteractions.class, KnightInteractions.class, BruteInteractions.class,
        WarlockInteractions.class, MageInteractions.class, RangerInteractions.class, GlobalInteractions.class,
        AugmentStatModule.class,
        GenericOverrides.class, AssassinOverrides.class, KnightOverrides.class, BruteOverrides.class,
        WarlockOverrides.class, MageOverrides.class, RangerOverrides.class})
interface ChampionsModule {

    @Binds
    @IntoMap
    @ClassKey(RolesFeature.class)
    Feature roles(RolesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(BuildsFeature.class)
    Feature builds(BuildsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SkillsFeature.class)
    Feature skills(SkillsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CombatFeature.class)
    Feature combat(CombatFeature feature);

    @Binds
    @IntoMap
    @ClassKey(StatsFeature.class)
    Feature stats(StatsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SettingsFeature.class)
    Feature settings(SettingsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TipsFeature.class)
    Feature tips(TipsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(AchievementsFeature.class)
    Feature achievements(AchievementsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(AdminFeature.class)
    Feature admin(AdminFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ArmorFeature.class)
    Feature armor(ArmorFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WeaponsFeature.class)
    Feature weapons(WeaponsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(LegendsFeature.class)
    Feature legends(LegendsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(KatanaFeature.class)
    Feature katana(KatanaFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SuppliesFeature.class)
    Feature supplies(SuppliesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(AugmentsFeature.class)
    Feature augments(AugmentsFeature feature);

    @Provides
    @Singleton
    static TypedConfig<ChampionsCombatConfig> combatConfig(Champions plugin) {
        return TypedConfig.of(plugin, "config", ChampionsCombatConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<KitConfig> kitConfig(Champions plugin) {
        return TypedConfig.of(plugin, "config", KitConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<SkillDisplayConfig> skillDisplayConfig(Champions plugin) {
        return TypedConfig.of(plugin, "config", SkillDisplayConfig::read);
    }

}
