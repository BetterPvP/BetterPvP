package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.greed;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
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
public class GreedRune implements Socketable, Reloadable {

    public static final NamespacedKey KEY = new NamespacedKey(JavaPlugin.getPlugin(Core.class), "pickpocket");

    private final Provider<GreedRuneItem> itemProvider;
    private double percentageBonus = 0.10;

    @Inject
    GreedRune(Provider<GreedRuneItem> itemProvider) {
        this.itemProvider = itemProvider;
    }

    public double getPercentageBonus() {
        return percentageBonus;
    }

    @Override
    public @NotNull String getDescription() {
        return String.format("Slain enemies drop <coins>%s%%</coins> more coins on death.", UtilFormat.formatNumber(percentageBonus * 100));
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("core.item.rune.greed.name");
    }

    @Override
    public @NotNull List<Component> getDescriptionLines() {
        return Arrays.asList(Translations.componentLines("core.item.rune.greed.lore",
                RuneLore.coins(UtilFormat.formatNumber(percentageBonus * 100) + "%")));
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
        return "Rune of Greed";
    }

    @Override
    public void reload() {
        final Config config = Config.item(Core.class, itemProvider.get());
        this.percentageBonus = config.getConfig("percentageBonus", 0.10, Double.class);
    }
}
