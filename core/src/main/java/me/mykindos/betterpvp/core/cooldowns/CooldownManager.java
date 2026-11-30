package me.mykindos.betterpvp.core.cooldowns;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Synchronized;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.cooldowns.events.CooldownEvent;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.display.component.TimedComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

@CustomLog
@Singleton
public class CooldownManager extends Manager<String, ConcurrentHashMap<String, Cooldown>> {

    private final ClientManager clientManager;
    private final CooldownLabels labels;
    private final CooldownActionBar actionBar;

    @Inject
    CooldownManager(@NotNull ClientManager clientManager, @NotNull ItemFactory itemFactory) {
        this.clientManager = clientManager;
        this.labels = new CooldownLabels(itemFactory);
        this.actionBar = new CooldownActionBar(labels);
    }

    /**
     * Registers the localized display name for a cooldown identifier. Safe to call repeatedly (idempotent).
     */
    public void registerDisplayName(@NotNull String cooldownName, @NotNull ComponentLike displayName) {
        labels.registerDisplayName(cooldownName, displayName);
    }

    /**
     * Starts a cooldown that clears on death, with no action bar.
     *
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     */
    public boolean use(Player player, String ability, double duration, boolean inform) {
        return use(player, ability, duration, inform, true);
    }

    /**
     * Starts a cooldown with no action bar.
     *
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     */
    public boolean use(Player player, String ability, double duration, boolean inform, boolean removeOnDeath) {
        return use(player, ability, duration, inform, removeOnDeath, false, x -> false);
    }

    /**
     * Starts a cooldown with no action bar.
     *
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     */
    public boolean use(Player player, String ability, double duration, boolean inform, boolean removeOnDeath, boolean cancellable) {
        return use(player, ability, duration, inform, removeOnDeath, cancellable, x -> false);
    }

    /**
     * Starts a cooldown whose action bar shows while the player holds {@code actionBarHeldItem}.
     *
     * @param actionBarHeldItem the item the player must hold to see the action bar, or {@code null} for the item
     *                          held right now
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     * @throws IllegalArgumentException when {@code actionBarHeldItem} is {@code null} and the player holds no custom item
     */
    public boolean use(Player player, String ability, double duration, boolean inform, boolean removeOnDeath, boolean cancellable, @Nullable BaseItem actionBarHeldItem) {
        final BaseItem heldItem = actionBarHeldItem == null ? labels.heldBaseItem(player) : actionBarHeldItem;
        return use(player, ability, duration, inform, removeOnDeath, cancellable, gmr -> labels.isHolding(player, heldItem));
    }

    /**
     * Starts a cooldown whose action bar always or never shows.
     *
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     */
    public boolean use(Player player, String ability, double duration, boolean inform, boolean removeOnDeath, boolean cancellable, boolean actionBar) {
        return use(player, ability, duration, inform, removeOnDeath, cancellable, x -> actionBar);
    }

    /**
     * Starts a cooldown whose action bar shows while {@code actionBarCondition} holds.
     *
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     */
    public boolean use(Player player, String ability, double duration, boolean inform, boolean removeOnDeath, boolean cancellable, @Nullable Predicate<Gamer> actionBarCondition) {
        return use(player, ability, duration, inform, removeOnDeath, cancellable, actionBarCondition, 1000);
    }

    /**
     * Starts a cooldown whose action bar shows while {@code actionBarCondition} holds, at the given priority.
     *
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     */
    public boolean use(Player player, String ability, double duration, boolean inform, boolean removeOnDeath, boolean cancellable, @Nullable Predicate<Gamer> actionBarCondition, int actionBarPriority) {
        return use(player, ability, duration, inform, removeOnDeath, cancellable, actionBarCondition, actionBarPriority, null);
    }

    /**
     * Starts a cooldown that runs {@code onExpire} when it runs out or is removed.
     *
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     */
    public boolean use(Player player, String ability, double duration, boolean inform, boolean removeOnDeath, boolean cancellable, @Nullable Predicate<Gamer> actionBarCondition, int actionBarPriority, Consumer<Cooldown> onExpire) {
        return use(player, ability, CooldownRequest.builder()
                .duration(duration)
                .inform(inform)
                .removeOnDeath(removeOnDeath)
                .cancellable(cancellable)
                .actionBarCondition(actionBarCondition)
                .actionBarPriority(actionBarPriority)
                .onExpire(onExpire)
                .build());
    }

    /**
     * Starts a cooldown on {@code ability} for the player. An operator in creative is never put on cooldown. While
     * the cooldown runs, another use is refused, and the player is told so when the request asks to inform.
     *
     * @return {@code true} if the cooldown started, {@code false} if it was already running or its event was cancelled
     */
    public boolean use(@NotNull Player player, @NotNull String ability, @NotNull CooldownRequest request) {
        final Gamer gamer = clientManager.search().online(player).getGamer();
        final String key = player.getUniqueId().toString();

        TimedComponent actionBarComponent = null;
        if (request.getActionBarCondition() != null) {
            actionBarComponent = actionBar.single(gamer, ability, request.getDuration(),
                    request.getActionBarCondition(), () -> getObject(key));
        }

        final ConcurrentHashMap<String, Cooldown> cooldowns = getObject(key).orElseGet(() -> {
            final ConcurrentHashMap<String, Cooldown> created = new ConcurrentHashMap<>();
            objects.put(key, created);
            return created;
        });

        if (player.isOp() && player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }

        if (hasCooldown(player, ability)) {
            if (request.isInform()) {
                informCooldown(player, ability);
            }
            return false;
        }

        final Cooldown cooldown = new Cooldown(ability, request.getDuration(), System.currentTimeMillis(),
                request.isRemoveOnDeath(), request.isInform(), request.isCancellable());
        if (request.getOnExpire() != null) {
            cooldown.setOnExpire(request.getOnExpire());
        }

        final CooldownEvent event = UtilServer.callEvent(new CooldownEvent(player, cooldown));
        if (event.isCancelled()) {
            return false;
        }

        cooldowns.put(ability, cooldown);
        if (actionBarComponent != null) {
            gamer.getActionBar().add(request.getActionBarPriority(), actionBarComponent);
        }
        return true;
    }

    /**
     * Whether the player has a cooldown running on {@code ability}.
     */
    public boolean hasCooldown(Player player, String ability) {
        return getObject(player.getUniqueId().toString())
                .map(cooldowns -> cooldowns.containsKey(ability))
                .orElse(false);
    }

    /**
     * Tells the player how long is left on {@code ability}.
     */
    public void informCooldown(Player player, String ability) {
        UtilMessage.message(player, "core.prefix.cooldown", "core.cooldown.on_cooldown",
                CooldownLabels.displayName(ability).color(NamedTextColor.GREEN),
                Component.text(String.valueOf(Math.max(0, getAbilityRecharge(player, ability).getRemaining())), NamedTextColor.GREEN));
    }

    /**
     * Takes {@code reductionSeconds} off what is left of the cooldown on {@code ability}. A negative reduction never
     * adds time, and an ability with no cooldown is left alone.
     */
    public void reduceCooldown(Player player, String ability, double reductionSeconds) {
        getObject(player.getUniqueId().toString()).ifPresent(cooldowns -> {
            final Cooldown cooldown = cooldowns.get(ability);
            if (cooldown == null) {
                return;
            }

            final long reductionMillis = (long) (reductionSeconds * 1000);
            final long newSystemTime = Math.min(cooldown.getSystemTime() - reductionMillis, cooldown.getSystemTime());
            cooldowns.put(ability, new Cooldown(ability, cooldown.getSeconds() / 1000.0, newSystemTime,
                    cooldown.isRemoveOnDeath(), cooldown.isInform(), cooldown.isCancellable()));
        });
    }

    /**
     * The cooldown running on {@code ability}, or {@code null} if there is none.
     */
    public Cooldown getAbilityRecharge(Player player, String ability) {
        return getObject(player.getUniqueId().toString())
                .map(cooldowns -> cooldowns.get(ability))
                .orElse(null);
    }

    /**
     * Ends the cooldown on {@code ability} early and runs its expiry. Unless silent, the player is told it recharged.
     */
    public void removeCooldown(Player player, String ability, boolean silent) {
        getObject(player.getUniqueId().toString()).ifPresent(cooldowns -> {
            final Cooldown cooldown = cooldowns.remove(ability);
            if (cooldown == null) {
                return;
            }

            if (cooldown.getOnExpire() != null) {
                cooldown.getOnExpire().accept(cooldown);
            }

            if (!silent) {
                announceRecharge(player, ability, "core.prefix.recharge");
            }
        });
    }

    /**
     * Applies a cooldown and adds a smart action bar component that always displays the
     * sibling interaction with the least remaining cooldown time.
     * <p>
     * Only adds the action bar component if the cooldown was successfully applied (not
     * already on cooldown, not cancelled by a {@link CooldownEvent}).
     * Only shows the action bar while the player holds the specified {@link BaseItem}.
     *
     * @param player               the player using the ability
     * @param ability              the cooldown name for this specific ability
     * @param duration             cooldown duration in seconds
     * @param inform               whether to notify the player about the cooldown
     * @param removeOnDeath        whether the cooldown clears on death
     * @param cancellable          whether the cooldown can be cancelled externally
     * @param actionBarHeldItem    the BaseItem the player must hold to see the action bar
     * @param siblingCooldownNames cooldown names of all displayed-cooldown interactions on this item
     * @param actionBarPriority    priority for the action bar component
     * @return true if the cooldown was applied successfully
     */
    public boolean useWithSiblingActionBar(@NotNull Player player, @NotNull String ability, double duration,
                                            boolean inform, boolean removeOnDeath, boolean cancellable,
                                            @NotNull BaseItem actionBarHeldItem,
                                            @NotNull List<String> siblingCooldownNames,
                                            int actionBarPriority) {
        if (!use(player, ability, duration, inform, removeOnDeath, cancellable, (Predicate<Gamer>) null)) {
            return false;
        }

        final String expectedItemKey = labels.resolveItemKey(actionBarHeldItem);
        if (expectedItemKey == null) {
            return true; // Cooldown applied, but an unregistered item gets no action bar
        }

        final String key = player.getUniqueId().toString();
        final Gamer gamer = clientManager.search().online(player).getGamer();
        gamer.getActionBar().add(actionBarPriority, actionBar.siblings(player, ability, duration, expectedItemKey,
                siblingCooldownNames, () -> getObject(key)));
        return true;
    }

    /**
     * Clears every cooldown that has run out, telling the player when the cooldown asks to inform, and running its
     * expiry. Players left with no cooldowns are dropped.
     */
    @Synchronized
    public void processCooldowns() {
        objects.forEach((key, value) -> value.entrySet().removeIf(entry -> {
            final Cooldown cd = entry.getValue();
            if (cd.getRemaining() > 0) {
                return false;
            }

            if (cd.isInform()) {
                final Player player = Bukkit.getPlayer(UUID.fromString(key));
                if (player != null) {
                    announceRecharge(player, entry.getKey(), "core.prefix.cooldown");
                }
            }

            if (cd.getOnExpire() != null) {
                cd.getOnExpire().accept(cd);
            }
            return true;
        }));

        objects.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    private void announceRecharge(@NotNull Player player, @NotNull String ability, @NotNull String prefixKey) {
        final Client client = clientManager.search().online(player);
        final boolean soundSetting = (boolean) client.getProperty(ClientProperty.COOLDOWN_SOUNDS_ENABLED).orElse(false);
        if (soundSetting) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.4f, 3.0f);
        }

        UtilMessage.message(player, prefixKey, "core.cooldown.recharged",
                CooldownLabels.displayName(ability).color(NamedTextColor.GREEN));
    }
}
