package me.mykindos.betterpvp.champions.champions.roles;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.commands.KitCommand;
import me.mykindos.betterpvp.champions.champions.npc.KitSelectorListener;
import me.mykindos.betterpvp.champions.champions.roles.listeners.ClassSelectorListener;
import me.mykindos.betterpvp.champions.champions.roles.listeners.RoleArmorListener;
import me.mykindos.betterpvp.champions.champions.roles.listeners.RoleListener;
import me.mykindos.betterpvp.champions.champions.roles.listeners.RoleStatListener;
import me.mykindos.betterpvp.champions.champions.roles.listeners.RoleStatsListener;
import me.mykindos.betterpvp.champions.champions.roles.listeners.roleeffects.AssassinListener;
import me.mykindos.betterpvp.champions.item.PortableAssassinSelector;
import me.mykindos.betterpvp.champions.item.PortableBruteSelector;
import me.mykindos.betterpvp.champions.item.PortableKnightSelector;
import me.mykindos.betterpvp.champions.item.PortableMageSelector;
import me.mykindos.betterpvp.champions.item.PortableRangerSelector;
import me.mykindos.betterpvp.champions.item.PortableWarlockSelector;
import me.mykindos.betterpvp.champions.item.component.armor.RoleArmorComponentListener;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Roles: picking a class from armour, kit selectors and portable selectors, role effects, role stats and {@code /kit}.
 */
public final class RolesFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final List<BaseItem> items;

    @Inject
    RolesFeature(ClassSelectorListener classSelectorListener,
            RoleArmorListener roleArmorListener,
            RoleListener roleListener,
            RoleStatListener roleStatListener,
            RoleStatsListener roleStatsListener,
            AssassinListener assassinListener,
            RoleArmorComponentListener roleArmorComponentListener,
            KitSelectorListener kitSelectorListener,
            KitCommand kitCommand,
            PortableAssassinSelector portableAssassinSelector,
            PortableBruteSelector portableBruteSelector,
            PortableKnightSelector portableKnightSelector,
            PortableMageSelector portableMageSelector,
            PortableRangerSelector portableRangerSelector,
            PortableWarlockSelector portableWarlockSelector) {
        this.listeners = List.of(classSelectorListener, roleArmorListener, roleListener, roleStatListener,
                roleStatsListener, assassinListener, roleArmorComponentListener, kitSelectorListener);
        this.commands = List.of(kitCommand);
        this.items = List.of(portableAssassinSelector, portableBruteSelector, portableKnightSelector,
                portableMageSelector, portableRangerSelector, portableWarlockSelector);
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
    public Collection<Reloadable> reloadables() {
        return items.stream().filter(Reloadable.class::isInstance).map(Reloadable.class::cast).toList();
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .items(items.toArray(BaseItem[]::new))
                .build();
    }

}
