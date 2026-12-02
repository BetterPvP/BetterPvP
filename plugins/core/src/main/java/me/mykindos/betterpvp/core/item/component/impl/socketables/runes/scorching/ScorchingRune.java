package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.scorching;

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
public class ScorchingRune implements Socketable, Reloadable {

    public static final NamespacedKey KEY = new NamespacedKey(JavaPlugin.getPlugin(Core.class), "scorching");
    private final Provider<ScorchingRuneItem> itemProvider;
    @Getter
    private double chance = 0.30;
    @Getter
    private double duration = 2.5;

    @Inject
    ScorchingRune(Provider<ScorchingRuneItem> itemProvider) {
        this.itemProvider = itemProvider;
    }

    @Override
    public @NotNull String getName() {
        return "Rune of Scorching";
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("core.item.rune.scorching.name");
    }

    @Override
    public @NotNull String getDescription() {
        return String.format("Melee attacks have a <val>%s%%</val> chance to set enemies on fire for <time>%ss</time>.",
                UtilFormat.formatNumber(getChance() * 100),
                UtilFormat.formatNumber(getDuration()));
    }

    @Override
    public @NotNull List<Component> getDescriptionLines() {
        return Arrays.asList(Translations.componentLines("core.item.rune.scorching.lore",
                RuneLore.val(UtilFormat.formatNumber(getChance() * 100) + "%"),
                RuneLore.time(UtilFormat.formatNumber(getDuration()) + "s")));
    }

    @Override
    public @NotNull NamespacedKey getKey() {
        return KEY;
    }

    @Override
    public @NotNull Collection <@NotNull SocketableGroup> getGroups() {
        return List.of(SocketableGroups.MELEE_WEAPON);
    }

    @Override
    public void reload() {
        final Config config = Config.item(Core.class, itemProvider.get());
        this.chance = config.getConfig("fire-chance", 0.30, Double.class);
        this.duration = config.getConfig("fire-duration", 2.5, Double.class);
    }
}
