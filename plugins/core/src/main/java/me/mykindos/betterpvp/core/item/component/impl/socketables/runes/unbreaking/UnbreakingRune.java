package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.unbreaking;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroup;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroups;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

@Singleton
@EqualsAndHashCode
public class UnbreakingRune implements Socketable {

    public static final NamespacedKey KEY = new NamespacedKey(JavaPlugin.getPlugin(Core.class), "unbreaking");

    @Inject
    UnbreakingRune() {
    }

    @Override
    public @NotNull String getDescription() {
        return "Prevents items from losing durability when used.";
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("core.item.rune.unbreaking.name");
    }

    @Override
    public @NotNull List<Component> getDescriptionLines() {
        return Arrays.asList(Translations.componentLines("core.item.rune.unbreaking.lore"));
    }

    @Override
    public @NotNull NamespacedKey getKey() {
        return KEY;
    }

    @Override
    public @NotNull String getName() {
        return "Rune of Unbreaking";
    }

    @Override
    public @NotNull Collection<@NotNull SocketableGroup> getGroups() {
        return Collections.singleton(SocketableGroups.ALL);
    }

    @Override
    public boolean canApply(@NotNull Item item) {
        return Socketable.super.canApply(item) && Socketable.isDamageable(item);
    }
}
