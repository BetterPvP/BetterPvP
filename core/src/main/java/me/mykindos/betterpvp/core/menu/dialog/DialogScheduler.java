package me.mykindos.betterpvp.core.menu.dialog;

/**
 * Runs dialog work a few ticks later, such as settling a pressed button back to normal.
 */
public interface DialogScheduler {

    void later(int ticks, Runnable task);
}
