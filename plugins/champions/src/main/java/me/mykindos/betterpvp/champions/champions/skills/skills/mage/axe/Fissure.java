package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;


import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.FissureBlock;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.FissureCast;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.FissurePath;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DebuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.WorldSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;


@Singleton
public class Fissure extends Skill implements InteractSkill, CooldownSkill, Listener, DamageSkill, DebuffSkill, OffensiveSkill, WorldSkill {

    private final WorldBlockHandler blockHandler;
    private int fissureDistance;
    private int fissureDistanceIncreasePerLevel;
    private double fissureExpireDuration;
    private double damagePerBlock;
    private double damagePerBlockIncreasePerLevel;
    private double effectDuration;
    private double effectDurationIncreasePerLevel;
    private int slownessLevel;
    private List<String> forbiddenBlockTypes;

    private final List<FissureCast> activeCasts = new ArrayList<>();
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    Fissure(Champions champions, ChampionsManager championsManager, WorldBlockHandler blockHandler,
            DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.blockHandler = blockHandler;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Fissure";
    }

    @Override
    public Component[] getDescription(int level) {
        Component slowDuration = getValueComponent(this::getSlowDuration, level);
        Component damage = getValueComponent(this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slowness = Translations.component("champions.skill.effect.slowness",
                Component.text("II")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.fissure.description", slowDuration, damage, cooldown, slowness);
    }

    public double getDamage(int blocksTraveled, int level) {
        return getDamage(level) * blocksTraveled;
    }

    public double getDamage(int level) {
        return (damagePerBlock + ((level - 1) * damagePerBlockIncreasePerLevel));
    }

    public double getSlowDuration(int level) {
        return effectDuration + ((level - 1) * effectDurationIncreasePerLevel);
    }

    public int getFissureDistance(int level) {
        return fissureDistance + ((level - 1) * fissureDistanceIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public boolean canUse(Player player) {
        if (!Footing.isGrounded(player)) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.mage.fissure.grounded", getDisplayName().color(NamedTextColor.GREEN));
            return false;
        }

        return true;
    }

    public boolean activate(Player player, int level) {
        activeCasts.add(createFissure(player, level));
        return true;
    }


    public FissureCast createFissure(Player player, int level) {
        FissureCast fissureCast = new FissureCast(this, player, level, getFissureDistance(level));
        FissurePath fissurePath = new FissurePath();
        fissurePath.createPath(fissureCast);
        fissureCast.setFissurePath(fissurePath);

        if (!fissurePath.getFissureBlocks().isEmpty()) {
            for (FissureBlock fissureBlock : fissurePath.getFissureBlocks()) {
                Block block = fissureBlock.getBlock();

                player.getWorld().playEffect(block.getLocation(), Effect.DESTROY_BLOCK, block.getBlockData());
                player.getWorld().playEffect(block.getLocation().add(0, 1, 0), Effect.DESTROY_BLOCK, block.getBlockData());

                for (LivingEntity entity : fissureBlock.getNearbyEntities()) {
                    if (entity.getLocation().getBlockY() == block.getY() + 1 || entity.getLocation().getBlock().equals(block)) {
                        championsManager.getEffects().addEffect(entity, player, EffectTypes.SLOWNESS,slownessLevel, (long) (getSlowDuration(level) * 1000));
                        championsManager.getEffects().addEffect(entity, player, EffectTypes.NO_JUMP, (long) (getSlowDuration(level) * 1000));

                    }
                }
            }
        }

        return fissureCast;
    }

    @UpdateEvent
    public void processFissures() {
        activeCasts.removeIf(fissureCast -> {
            if (fissureCast.isFinished()) {
                return true;
            }

            fissureCast.process();
            return false;
        });
    }

    public void doBlockUpdate(FissureCast fissureCast, FissureBlock fissureBlock) {
        Block targetBlock = fissureBlock.getBlock();
        if (BlockKinds.airFoliage(targetBlock)) {
            Material materialToSet = fissureBlock.getMaterialToSet();

            blockHandler.addRestoreBlock(fissureCast.getPlayer(), targetBlock, fissureBlock.getBlockData(), materialToSet, (long) (fissureExpireDuration * 1000), true, "Fissure");
            targetBlock.getWorld().playEffect(targetBlock.getLocation(), Effect.DESTROY_BLOCK, materialToSet.createBlockData());

            Location startLocation = fissureCast.getFissurePath().getStartLocation();
            Location blockLocation = fissureBlock.getBlock().getLocation();

            processCollision(fissureCast, fissureBlock, (int) UtilMath.offset2d(startLocation, blockLocation));
        }
    }

    private void processCollision(FissureCast fissureCast, FissureBlock fissureBlock, int distance) {

        for (LivingEntity livingEntity : fissureBlock.getNearbyEntities()) {
            if (fissureCast.getEntitiesHit().contains(livingEntity.getUniqueId())) continue;

            double damage = getDamage(distance, fissureCast.getLevel());
            damageEventProcessor.processDamageEvent(new DamageEvent(livingEntity, fissureCast.getPlayer(), null,
                    new SkillDamageCause(this), damage, "Fissure"));

            UtilMessage.message(fissureCast.getPlayer(), getClassType().getDisplayName(), "champions.skill.hit-target", Component.text(livingEntity.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN));
            UtilMessage.message(livingEntity, getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(fissureCast.getPlayer().getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN));

            fissureCast.getEntitiesHit().add(livingEntity.getUniqueId());
        }

    }

    public boolean isForbiddenBlockType(Block block) {
        if (block.getState() instanceof Container) {
            return true;
        }

        if (block.getBlockData() instanceof Openable || block.getBlockData() instanceof Directional || block.getBlockData() instanceof Ageable) {
            return true;
        }

        if (!BlockKinds.solid(block)) {
            return true;
        }

        return forbiddenBlockTypes.stream().anyMatch(material -> block.getType().name().toLowerCase().contains(material.toLowerCase()));

    }


    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @SuppressWarnings("unchecked")
    @Override
    public void loadSkillConfig() {
        fissureDistance = getConfig("fissureDistance", 14, Integer.class);
        fissureDistanceIncreasePerLevel = getConfig("fissureDistanceIncreasePerLevel", 0, Integer.class);
        fissureExpireDuration = getConfig("fissureExpireDuration", 10.0, Double.class);
        damagePerBlock = getConfig("baseExtraDamagePerBlock", 0.6, Double.class);
        damagePerBlockIncreasePerLevel = getConfig("baseExtraDamagePerBlockIncreasePerLevel", 0.2, Double.class);
        effectDuration = getConfig("effectDuration", 1.0, Double.class);
        effectDurationIncreasePerLevel = getConfig("effectDurationIncreasePerLevel", 1.0, Double.class);
        slownessLevel = getConfig("slownessLevel", 2, Integer.class);

        var forbidden = List.of("TNT", "ENCHANTING_TABLE");
        forbiddenBlockTypes = getConfig("fissureForbiddenBlocks", forbidden, List.class);

    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }
}
