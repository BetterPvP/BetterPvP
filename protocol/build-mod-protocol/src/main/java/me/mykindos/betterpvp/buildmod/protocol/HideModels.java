package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks to hide placed models and the models of props from this player alone, or to show them again. */
@Value
public class HideModels {

    boolean hidden;
}
