package me.mykindos.betterpvp.core.world.settler;

import com.fasterxml.jackson.annotation.JsonAlias;

/** Why a settler left its site. */
public enum SettlerLeaveReason {
    DISMISSED,
    /** Records also hold it under the name UNPAID. */
    @JsonAlias("UNPAID")
    UNHAPPY
}
