package me.mykindos.betterpvp.core.playerstate.session;

/** Builds the flush registry for tests outside its package, since only Dagger builds it in the plugin. */
public final class PlayerDataFlushesFixture {

    private PlayerDataFlushesFixture() {
    }

    public static PlayerDataFlushes create() {
        return new PlayerDataFlushes();
    }
}
