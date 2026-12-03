package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;


import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.UUID;

@Singleton
@SkillTags(SkillTag.DEFENSIVE)
public class DefensiveStance extends ChannelSkill implements CooldownSkill, InteractSkill, EnergyChannelSkill {

    private double baseDamage;

    private double damageIncreasePerLevel;

    private double baseDamageReduction;

    private double damageReductionPerLevel;

    private boolean blocksMelee;

    private boolean blocksArrow;

    private double baseFrontalBlockAngle;

    private double frontalBlockAngleIncreasePerLevel;

    private final DamageEventProcessor damageEventProcessor;

    @Inject
    DefensiveStance(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }


    @Override
    public String getName() {
        return "Defensive Stance";
    }

    @Override
    public Component[] getDescription(int level) {
        Component reduction = getValueComponent(this::getDamageReduction, level, 100, 0, "%");
        Component damage = getValueComponent(this::getDamage, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.defensive-stance.description",
                reduction,
                damage,
                energy,
                cooldown
        );
    }

    /**
     * Gets the total frontal block angle in degrees
     * @param level
     * @return
     */
    public double getFrontalBlockAngle(int level) {
        return baseFrontalBlockAngle + (frontalBlockAngleIncreasePerLevel * (level - 1));
    }

    public double getDamage(int level) {
        return baseDamage + (damageIncreasePerLevel * (level - 1));
    }

    public double getDamageReduction(int level) {
        return baseDamageReduction + (damageReductionPerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }


    @EventHandler
    public void onDamage(DamageEvent event) {
        if (event.isCancelled()) return;
        if (blocksMelee && blocksArrow) {
            if (!(event.getBukkitCause() == DamageCause.ENTITY_ATTACK || event.getBukkitCause() != DamageCause.PROJECTILE)) return;
        } else if (blocksMelee) {
            if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        } else if (blocksArrow) {
            if (event.getBukkitCause() != DamageCause.PROJECTILE) return;
        } else return;

        if (!(event.getDamagee() instanceof Player player)) return;
        if (!active.contains(player.getUniqueId())) return;
        Gamer gamer = championsManager.getClientManager().search().online(player).getGamer();
        if (!gamer.isHoldingRightClick()) return;
        if (event.getDamager() == null) return;

        int level = getLevel(player);
        if (level > 0) {
            Vector look = player.getLocation().getDirection();
            look.setY(0);
            look.normalize();

            Vector from = UtilVelocity.getTrajectory(player, event.getDamager());
            from.normalize();

            //frontal block angle is in total, divide in half to get side
            double threshold = 1 - Math.cos(Math.toRadians(getFrontalBlockAngle(level) / 2));
            if (look.subtract(from).length() > threshold) {
                return;
            }

            event.getDamager().setVelocity(player.getEyeLocation().getDirection().add(new Vector(0, 0.5, 0)).multiply(1));

            DamageEvent DamageEvent = new DamageEvent(event.getDamager(), player, null, new SkillDamageCause(this), getDamage(level), getName());
            damageEventProcessor.processDamageEvent(DamageEvent);
            event.addModifier(new SkillDamageModifier.Multiplier(this, (1.0 - getDamageReduction(level))));
            if (event.getDamage() <= 0) {
                event.cancel(getName());
            }
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1.0F, 2.0F);
        }

    }

    @UpdateEvent
    public void useEnergy() {
        final Iterator<UUID> iterator = active.iterator();
        while (iterator.hasNext()) {
            Player player = Bukkit.getPlayer(iterator.next());
            if (player == null) {
                iterator.remove();
                continue;
            }

            int level = getLevel(player);

            Gamer gamer = championsManager.getClientManager().search().online(player).getGamer();
            if (!gamer.isHoldingRightClick()
                    || !championsManager.getEnergy().use(player, getName(), getEnergy(player, level) / 20, true)
                    || (level <= 0)
                    || !isHolding(player)) {

                iterator.remove();
            }
            else {
                new SoundEffect(Sound.BLOCK_STONE_STEP, 1.0f, 1.0f).play(player.getEyeLocation());
                Particle.BLOCK.builder()
                        .data(Material.STONE.createBlockData())
                        .count(10)
                        .location(player.getLocation().add(0, player.getHeight() / 2, 0))
                        .offset(0.5, 0.25, 0.5)
                        .allPlayers()
                        .spawn();
            }

        }

    }

    @Override
    public boolean isShieldInvisible() {
        return false;
    }

    @Override
    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public boolean activate(Player player, int level) {
        active.add(player.getUniqueId());
        return true;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
        baseDamageReduction = getConfig("baseDamageReduction", 100.0, Double.class);
        damageReductionPerLevel = getConfig("damageReductionPerLevel", 0.0, Double.class);
        baseFrontalBlockAngle = getConfig("baseFrontalBlockAngle", 180.0, Double.class);
        frontalBlockAngleIncreasePerLevel = getConfig("frontalBlockAngleIncreasePerLevel", 0.0, Double.class);
        blocksMelee = getConfig("blocksMelee", true, Boolean.class);
        blocksArrow = getConfig("blocksArrow", false, Boolean.class);
    }


}
