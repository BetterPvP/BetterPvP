package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Set;
import java.util.function.Function;

/**
 * Builds a {@link SkillChainProvider} for tests outside its package.
 */
public final class SkillChains {

    private SkillChains() {
    }

    public static SkillChainProvider provider(BuildManager buildManager, RoleManager roleManager,
                                              ActiveInteractionTracker tracker,
                                              Collection<? extends SkillInteractionBinding> bindings,
                                              Set<SkillChainOverride> overrides,
                                              Set<SkillChainListener> listeners,
                                              Function<@NotNull ItemStack, @Nullable SkillType> slotOf) {
        return new SkillChainProvider(buildManager, roleManager, tracker, bindings, overrides, listeners, slotOf);
    }
}
