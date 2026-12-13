package me.mykindos.betterpvp.core.item.component.impl.stat;

/**
 * A stat type registry for tests outside this package, whose injected constructor is package-private.
 */
public final class TestStatTypes {

    private TestStatTypes() {
    }

    public static StatTypeRegistry registry(StatType<?>... types) {
        final StatTypeRegistry registry = new StatTypeRegistry();
        for (StatType<?> type : types) {
            registry.register(type);
        }
        return registry;
    }
}
