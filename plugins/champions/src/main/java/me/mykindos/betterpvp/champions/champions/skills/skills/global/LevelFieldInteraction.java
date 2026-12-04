package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.model.data.CustomDataType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Level Field: a player fighting outnumbered deals more melee damage and takes less from melee, for each enemy more
 * than their side has nearby, up to a cap. Mobs count as half an enemy.
 * <p>
 * Damage dealt runs at {@code LOW} and damage taken at {@code HIGHEST}, where the listener's handlers ran. The action
 * bar's count was worked out every 250 ms by an updater; it is now a background tick that acts every fifth tick and
 * hands the count to the skill, which draws it.
 */
@Singleton
public class LevelFieldInteraction extends SkillInteraction<LevelField> {

    private final List<SkillInteraction<LevelField>> background;

    @Inject
    LevelFieldInteraction(LevelField skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_LOW, levels, costs);
        this.background = List.of(new Defend(), new Display());
    }

    @Override
    public @NotNull List<SkillInteraction<LevelField>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            attack(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** A melee hit the player deals. */
    void attack(Player attacker, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        apply(attacker, event, true, level);
    }

    /** A hit the player takes from an entity's attack. */
    void defend(Player defender, int level, DamageEvent event) {
        if (event.getBukkitCause() != DamageCause.ENTITY_ATTACK) return;
        apply(defender, event, false, level);
    }

    private void apply(Player player, DamageEvent event, boolean isAttacker, int level) {
        final double radius = skill.getRadius(1); // the listener used the level 1 radius here
        final List<LivingEntity> nearbyEnemiesList = UtilEntity.getNearbyEnemies(player, player.getLocation(), radius);
        nearbyEnemiesList.removeIf(LevelFieldInteraction::ignored);
        final int nearbyEnemies = effectiveEnemies(nearbyEnemiesList);
        final int nearbyAllies = UtilPlayer.getNearbyAllies(player, player.getLocation(), radius).size() + 1;
        final int nearbyDifference = nearbyEnemies - nearbyAllies;

        if (nearbyDifference < 1) return;

        final double damageMod = Math.min(nearbyDifference, skill.getMaxEnemies(level));
        if (isAttacker) {
            event.addModifier(new SkillDamageModifier.Flat(skill, damageMod * skill.getDamage(level)));
        } else {
            event.addModifier(new SkillDamageModifier.Flat(skill, -damageMod * skill.getDamageReduction(level)));
        }
    }

    /** Works out the count the action bar shows: enemies less allies (the player included) in range. */
    void updateDisplay(Player player, int level) {
        final List<KeyValue<LivingEntity, EntityProperty>> nearbyEntities = UtilEntity.getNearbyEntities(player,
                skill.getRadius(level));
        nearbyEntities.removeIf(entry -> ignored(entry.get()));

        int playerEnemies = 0;
        int nonPlayerEnemies = 0;
        int nearbyAllies = 1;
        for (KeyValue<LivingEntity, EntityProperty> entry : nearbyEntities) {
            if (entry.getValue() == EntityProperty.ENEMY) {
                if (entry.get() instanceof Player) {
                    playerEnemies++;
                } else {
                    nonPlayerEnemies++;
                }
            } else if (entry.getValue() == EntityProperty.FRIENDLY) {
                nearbyAllies++;
            }
        }
        skill.setNearbyDifference(player, playerEnemies + (nonPlayerEnemies / 2) - nearbyAllies);
    }

    /** Pets, chickens, spawned and owned mobs don't count. */
    private static boolean ignored(LivingEntity entity) {
        return entity instanceof Chicken || entity.hasMetadata("AlmPet") || UtilEntity.isPlayerSpawned(entity)
                || entity.getPersistentDataContainer().has(CoreNamespaceKeys.OWNER, CustomDataType.UUID);
    }

    private static int effectiveEnemies(List<LivingEntity> enemies) {
        int playerEnemies = 0;
        int nonPlayerEnemies = 0;
        for (LivingEntity enemy : enemies) {
            if (enemy instanceof Player) {
                playerEnemies++;
            } else {
                nonPlayerEnemies++;
            }
        }
        return playerEnemies + (nonPlayerEnemies / 2);
    }

    /** Melee hits taken, at {@code HIGHEST}. */
    private final class Defend extends SkillInteraction<LevelField> {

        private Defend() {
            super(LevelFieldInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST,
                    LevelFieldInteraction.this.levels, LevelFieldInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                defend(player, level, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** The action bar's count, every 250 ms. */
    private final class Display extends SkillInteraction<LevelField> {

        private Display() {
            super(LevelFieldInteraction.this.skill, InteractionInputs.TICK, LevelFieldInteraction.this.levels,
                    LevelFieldInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 5 == 0) { // the listener's updater ran every 250 ms
                updateDisplay(player, level);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
