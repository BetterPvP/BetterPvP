package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.detonation;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroup;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroups;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneLore;
import me.mykindos.betterpvp.core.item.config.Config;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

@Singleton
@EqualsAndHashCode
public class DetonationRune implements Socketable, Reloadable {

    public static final NamespacedKey KEY = new NamespacedKey(JavaPlugin.getPlugin(Core.class), "detonation");

    private final Provider<DetonationRuneItem> itemProvider;

    @Getter
    private double damage = 5.0;

    @Getter
    private double radius = 3.0;

    @Inject
    DetonationRune(Provider<DetonationRuneItem> itemProvider) {
        this.itemProvider = itemProvider;
    }

    @Override
    public @NotNull String getDescription() {
        return String.format(
                "Slain enemies explode, dealing <damage>%s</damage> damage to others within <val>%s</val> blocks.",
                UtilFormat.formatNumber(damage),
                UtilFormat.formatNumber(radius));
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("core.item.rune.detonation.name");
    }

    @Override
    public @NotNull List<Component> getDescriptionLines() {
        return Arrays.asList(Translations.componentLines("core.item.rune.detonation.lore",
                RuneLore.damage(UtilFormat.formatNumber(damage)),
                RuneLore.val(UtilFormat.formatNumber(radius))));
    }

    @Override
    public @NotNull Collection<@NotNull SocketableGroup> getGroups() {
        return List.of(SocketableGroups.MELEE_WEAPON);
    }

    @Override
    public @NotNull NamespacedKey getKey() {
        return KEY;
    }

    @Override
    public @NotNull String getName() {
        return "Rune of Detonation";
    }

    @Override
    public void reload() {
        final Config config = Config.item(Core.class, itemProvider.get());
        this.damage = config.getConfig("damage", 5.0, Double.class);
        this.radius = config.getConfig("radius", 3.0, Double.class);
    }
}
