package me.mykindos.betterpvp.core.interaction.input;

import lombok.Getter;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Built-in interaction input types. Display names are localized via {@code core.interaction.input.<key>}
 * translation keys (resolved per-viewer when rendered in item lore / messages).
 */
public enum InteractionInputs implements InteractionInput {

    // Click inputs
    RIGHT_CLICK("right-click"),
    LEFT_CLICK("left-click"),
    SHIFT_RIGHT_CLICK("shift-right-click"),
    SHIFT_LEFT_CLICK("shift-left-click"),

    // Inventory
    INVENTORY_LEFT_CLICK("left-click"),
    INVENTORY_RIGHT_CLICK("right-click"),

    // Hold inputs
    HOLD_RIGHT_CLICK("hold-right-click"),
    HOLD("hold"),

    // Movement inputs
    JUMP("jump"),
    DOUBLE_JUMP("double-jump"), // todo: implement
    SNEAK_START("sneak"),
    SNEAK_END("sneak-release"),
    SPRINT_START("sprint"),

    // Item action inputs
    DROP_ITEM("drop-item"),
    SWAP_HAND(Component.keybind("key.swapOffhand").appendSpace()
            .append(Translations.component("core.interaction.input.key"))),
    THROW("throw"),

    // Bow inputs
    BOW_DRAW("bow-draw"),
    // A shot reaches every chain: a bow skill's readied arrow and the bow passives all react to the same shot
    BOW_SHOOT("bow-shoot", true),

    // Passive trigger inputs (allow multiple roots)
    DAMAGE_DEALT("damage-dealt", true),
    DAMAGE_TAKEN("damage-taken", true),
    PROJECTILE_LAUNCH("projectile-launch", true),
    PROJECTILE_HIT("projectile-hit", true),
    KILL("kill", true),
    BLOCK_BREAK("block-break", true),

    // Passive (no trigger, effect delegated to interaction)
    PASSIVE("passive", true),
    // Every tick, but only for actors whose chain has a node bound to it
    TICK("tick", true),
    NONE("");

    @Getter
    private final Component displayName;
    private final String name;
    private final boolean allowsMultipleRoots;

    InteractionInputs(@NotNull String translationKey) {
        this(translationKey, false);
    }

    InteractionInputs(@NotNull String translationKey, boolean allowsMultipleRoots) {
        this.displayName = translationKey.isEmpty()
                ? Component.empty()
                : Translations.component("core.interaction.input." + translationKey);
        this.name = name();
        this.allowsMultipleRoots = allowsMultipleRoots;
    }

    InteractionInputs(@NotNull Component displayName) {
        this(displayName, false);
    }

    InteractionInputs(@NotNull Component displayName, boolean allowsMultipleRoots) {
        this.displayName = displayName;
        this.name = name();
        this.allowsMultipleRoots = allowsMultipleRoots;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public boolean allowsMultipleRoots() {
        return allowsMultipleRoots;
    }
}
