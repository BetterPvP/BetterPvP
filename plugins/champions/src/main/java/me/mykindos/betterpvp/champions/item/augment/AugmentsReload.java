package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Applies a reload of {@code augments.yml} to the game. The registry takes the new values, then every online player's
 * resolved augments and skill chains are worked out again, so an augment switched off stops working at once instead
 * of when the player next changes their build or equipment.
 * <p>
 * It runs after the config is read again: the {@link me.mykindos.betterpvp.core.config.TypedConfig} adds its reload
 * to the plugin's list when it is built, which is before this is, since the registry needs it.
 */
@Singleton
public class AugmentsReload implements Reloadable {

    private final SkillAugmentRegistry registry;
    private final AugmentResolver resolver;
    private final SkillChainProvider skillChains;

    @Inject
    AugmentsReload(SkillAugmentRegistry registry, AugmentResolver resolver, SkillChainProvider skillChains) {
        this.registry = registry;
        this.resolver = resolver;
        this.skillChains = skillChains;
    }

    @Override
    public void reload() {
        registry.reload();
        for (Player player : Bukkit.getOnlinePlayers()) {
            // The chain provider tells the resolver too; clearing it here as well doesn't depend on that wiring
            resolver.invalidate(player.getUniqueId());
            skillChains.invalidate(player);
        }
    }
}
