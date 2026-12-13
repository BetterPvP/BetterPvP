package me.mykindos.betterpvp.game.framework;

/** Builds a real {@link ServerController} for tests outside its package. */
public final class TestServerControllers {

    private TestServerControllers() {
    }

    public static ServerController create() {
        return new ServerController();
    }
}
