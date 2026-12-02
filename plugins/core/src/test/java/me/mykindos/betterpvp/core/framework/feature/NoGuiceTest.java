package me.mykindos.betterpvp.core.framework.feature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Core and every plugin build their services with Dagger, so Guice is not on the classpath. A dependency that brings
 * it back, or code that reaches for it, fails here first. CI runs this with the private modules checked out too.
 */
class NoGuiceTest {

    @Test
    void guiceIsNotOnTheClasspath() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("com.google.inject.Injector", false,
                NoGuiceTest.class.getClassLoader()));
    }
}
