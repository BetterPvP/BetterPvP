package me.mykindos.betterpvp.core.item.component.impl.socketables.augments;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroup;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroups;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Spike (CLANS-225): a test augment that overrides Leap's behaviour for whoever holds an axe it is socketed in.
 * <p>
 * It lives in core only because core's socketable set is closed to plugins: a Champions augment could neither join
 * {@code SocketablesModule} (so it gets no pedestal recipe) nor reach {@code SocketableRegistry} (so it would not
 * survive a save). Champions maps its key to the override.
 */
@Singleton
public class RecoilAugment implements Socketable {

    public static final NamespacedKey KEY = new NamespacedKey("core", "recoil_augment");

    @Inject
    RecoilAugment() {
    }

    @Override
    public @NotNull NamespacedKey getKey() {
        return KEY;
    }

    @Override
    public @NotNull String getName() {
        return "Recoil Augment";
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("core.item.augment.recoil.name");
    }

    @Override
    public @NotNull String getDescription() {
        return "Leap throws you backwards instead.";
    }

    @Override
    public @NotNull List<Component> getDescriptionLines() {
        return Arrays.asList(Translations.componentLines("core.item.augment.recoil.lore"));
    }

    @Override
    public @NotNull Collection<@NotNull SocketableGroup> getGroups() {
        return List.of(SocketableGroups.AXE);
    }
}
