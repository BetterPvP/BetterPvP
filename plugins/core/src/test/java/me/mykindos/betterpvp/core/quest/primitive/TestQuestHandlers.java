package me.mykindos.betterpvp.core.quest.primitive;

/**
 * Real quest primitive handlers for tests outside this package, whose injected constructor is package-private.
 */
public final class TestQuestHandlers {

    private TestQuestHandlers() {
    }

    public static QuestPrimitiveHandlers create() {
        return new QuestPrimitiveHandlers();
    }
}
