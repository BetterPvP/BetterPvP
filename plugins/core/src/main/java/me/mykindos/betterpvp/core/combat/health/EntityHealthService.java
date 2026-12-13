package me.mykindos.betterpvp.core.combat.health;

import com.google.common.base.Preconditions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.stat.ItemStat;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypes;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Singleton
public class EntityHealthService {

    private final ItemFactory itemFactory;
    private final EffectManager effectManager;

    @Inject
    EntityHealthService(ItemFactory itemFactory, EffectManager effectManager) {
        this.itemFactory = itemFactory;
        this.effectManager = effectManager;
    }

    public double getHealth(ItemStack[] healthItems) {
        final List<ItemInstance> itemInstances = itemFactory.fromArray(healthItems);
        double health = 0;
        for (ItemInstance itemInstance : itemInstances) {
            if (itemInstance == null) {
                continue;
            }

            final Optional<StatContainerComponent> componentOpt = itemInstance.getComponent(StatContainerComponent.class);
            if (componentOpt.isEmpty()) {
                continue;
            }

            final StatContainerComponent container = componentOpt.get();
            if (container.hasStat(StatTypes.HEALTH)) {
                health += container.getStat(StatTypes.HEALTH).orElseThrow().getValue();
            }

            final Optional<SocketableContainerComponent> socketableOpt = itemInstance.getComponent(SocketableContainerComponent.class);
            if (socketableOpt.isPresent()) {
                final SocketableContainerComponent socketableContainer = socketableOpt.get();
                for (Socketable socketable : socketableContainer.getSocketables()) {
                    for (ItemStat<?> stat : socketable.getStats()) {
                        if (stat.getType().equals(StatTypes.HEALTH)) {
                            health += (Double) stat.getValue();
                        }
                    }
                }
            }
        }
        return health;
    }

    public void setBaseHealth(LivingEntity entity, double baseHealth) {
        final AttributeInstance attribute = entity.getAttribute(Attribute.MAX_HEALTH);
        Preconditions.checkNotNull(attribute, "Entity does not have a max health attribute: " + entity.getName());
        attribute.setBaseValue(baseHealth);
    }

    public void resetBaseHealth(LivingEntity entity) {
        final AttributeInstance attribute = entity.getAttribute(Attribute.MAX_HEALTH);
        Preconditions.checkNotNull(attribute, "Entity does not have a max health attribute: " + entity.getName());
        attribute.setBaseValue(attribute.getDefaultValue());
    }

    public double getMaxHealth(LivingEntity entity) {
        final double baseHealth = Objects.requireNonNull(entity.getAttribute(Attribute.MAX_HEALTH)).getBaseValue();
        double additionalHealth = 0;

        final EntityEquipment equipment = entity.getEquipment();
        if (equipment != null) {
            additionalHealth += getHealth(equipment.getArmorContents());
        }

        return baseHealth + additionalHealth;
    }

    public double getBonusHealth(LivingEntity entity) {
        Optional<Effect> healthEffectOpt = effectManager.getEffect(entity, EffectTypes.HEALTH_BOOST);
        return healthEffectOpt.map(effect -> effect.getAmplifier() * 4.0d).orElse(0.0);
    }

    public double getHealth(LivingEntity entity) {
        return entity.getHealth();
    }

}
