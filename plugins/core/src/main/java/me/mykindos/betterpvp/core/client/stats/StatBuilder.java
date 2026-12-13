package me.mykindos.betterpvp.core.client.stats;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.client.stats.impl.IBuildableStat;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.client.stats.impl.champions.ChampionsSkillStat;
import me.mykindos.betterpvp.core.client.stats.impl.champions.RoleStat;
import me.mykindos.betterpvp.core.client.stats.impl.clans.ClanWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.clans.FieldsInteractableStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.DamageModifierStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.DamageStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.EffectDurationStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.LootChestStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.MinecraftStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.item.ItemStat;
import me.mykindos.betterpvp.core.client.stats.impl.dungeons.DungeonNativeStat;
import me.mykindos.betterpvp.core.client.stats.impl.dungeons.DungeonWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.events.BossStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapNativeStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.utility.StatValueType;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.server.Period;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.function.Supplier;

@Singleton
@CustomLog
public class StatBuilder {
    /** Every stat that can be rebuilt from its saved data. {@code StatBuilderTest} fails when one is missing. */
    static final List<Supplier<IBuildableStat>> BUILDABLE_STATS = List.of(
            BossStat::new,
            ChampionsSkillStat::new,
            ClanWrapperStat::new,
            DamageModifierStat::new,
            DamageStat::new,
            DungeonNativeStat::new,
            DungeonWrapperStat::new,
            EffectDurationStat::new,
            FieldsInteractableStat::new,
            GameTeamMapNativeStat::new,
            GameTeamMapWrapperStat::new,
            ItemStat::new,
            LootChestStat::new,
            MinecraftStat::new,
            RoleStat::new);

    private final DamageCauseRegistry damageCauseRegistry;

    @Inject
    StatBuilder(DamageCauseRegistry damageCauseRegistry) {
        this.damageCauseRegistry = damageCauseRegistry;
    }

    /** The damage cause a saved damage stat names, or {@code null} for a cause no longer registered. */
    public @Nullable DamageCause damageCause(String key) {
        return damageCauseRegistry.get(key);
    }

    public IStat getStatForStatData(@NotNull String statType, JSONObject data) {
        //todo make builder stats a map based on statType
        for (Supplier<IBuildableStat> buildableStat : BUILDABLE_STATS) {
            // copyFromStatData fills in the stat it is called on, so each attempt needs a fresh one
            IBuildableStat newInstance = null;
            try {
                newInstance = buildableStat.get();
                return newInstance.copyFromStatData(statType, data, this);
            } catch (IllegalArgumentException | JSONException exception) {
                if (newInstance != null && statType.equals(newInstance.getStatType())) {
                    log.error("Error creating a stat of type {} data {} ", statType, data, exception).submit();
                }
            } catch (Exception e) {
                log.error("Error getting stat for name {} {}", statType, data.toString(), e).submit();
            }
        }
        try {
            return ClientStat.valueOf(statType);
        } catch (IllegalArgumentException e) {
            log.warn("No stat found for {} {}", statType, data.toString()).submit();
            return new IStat() {
                @Override
                public Long getStat(StatContainer statContainer, StatFilterType type, @Nullable Period object) {
                    return statContainer.getProperty(type, object, this);
                }

                /**
                 * What type of stat this is, a LONG (default), DOUBLE, OR DURATION
                 *
                 * @return the type of stat
                 */
                @Override
                public @NotNull StatValueType getStatValueType() {
                    return StatValueType.LONG;
                }

                @Override
                public @NotNull String getStatType() {
                    return statType;
                }

                /**
                 * Get the jsonb data in string format for this object
                 *
                 * @return
                 */
                @Override
                public @Nullable JSONObject getJsonData() {
                    return data;
                }

                @Override
                public boolean isSavable() {
                    return true;
                }

                @Override
                public boolean containsStat(IStat otherStat) {
                    return this.equals(otherStat);
                }

                /**
                 * <p>Get the generic stat that includes this stat.</p>
                 * <p>{@link IStat#containsStat(IStat)} of the generic should be {@code true} for this stat</p>
                 *
                 * @return the generic stat
                 */
                @Override
                public @NotNull IStat getGenericStat() {
                    return this;
                }
            };
        }



    }

}
