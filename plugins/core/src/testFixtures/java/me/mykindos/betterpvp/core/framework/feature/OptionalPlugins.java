package me.mykindos.betterpvp.core.framework.feature;

import org.objenesis.ObjenesisStd;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Builds a plugin's Dagger component on a classpath without one of the plugins it can adapt to, the way a server
 * without that plugin would load it. Building the component loads the generated factory of every binding, so a binding
 * that needs a missing plugin's classes fails here instead of at startup.
 */
public final class OptionalPlugins {

    /** The packages of each optional plugin that some {@code @PluginAdapter} targets. */
    public static final Map<String, List<String>> PACKAGES = Map.of(
            "Champions", List.of("me.mykindos.betterpvp.champions."),
            "Golem", List.of("dev.brauw.golem."),
            "Mapper", List.of("dev.brauw.mapper."),
            "ModelEngine", List.of("com.ticxo.modelengine."),
            "MythicMobs", List.of("io.lumine.mythic."),
            "Progression", List.of("me.mykindos.betterpvp.progression."),
            "Shops", List.of("me.mykindos.betterpvp.shops."),
            "WorldEdit", List.of("com.sk89q.worldedit.", "com.fastasyncworldedit."));

    private OptionalPlugins() {
    }

    /**
     * Builds the component behind {@code componentName} with {@code plugin}'s packages hidden. Each factory argument is
     * an empty stand-in: a proxy for an interface, and an instance made without running a constructor for a class.
     *
     * @throws Throwable whatever loading or building the component throws
     */
    public static void buildWithout(String plugin, String componentName) throws Throwable {
        final List<String> hidden = PACKAGES.get(plugin);
        if (hidden == null) {
            throw new IllegalArgumentException("No packages listed for " + plugin);
        }
        final Thread thread = Thread.currentThread();
        final ClassLoader previous = thread.getContextClassLoader();
        try (URLClassLoader loader = new HidingClassLoader(classpath(), hidden)) {
            // Static setup in the plugins scans the classpath through the context loader, which has to be this one
            thread.setContextClassLoader(loader);
            final Class<?> component = Class.forName(componentName, true, loader);
            final Object factory = component.getMethod("factory").invoke(null);
            final Method create = Arrays.stream(factory.getClass().getMethods())
                    .filter(method -> method.getName().equals("create"))
                    .findFirst()
                    .orElseThrow();
            create.setAccessible(true);
            final Object[] arguments = Arrays.stream(create.getParameterTypes())
                    .map(type -> standIn(type, loader))
                    .toArray();
            try {
                create.invoke(factory, arguments);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    private static Object standIn(Class<?> type, ClassLoader loader) {
        if (type.isInterface()) {
            return Proxy.newProxyInstance(loader, new Class<?>[]{type}, (proxy, method, args) -> {
                throw new AssertionError(type.getSimpleName() + "." + method.getName()
                        + " was called while the component was built");
            });
        }
        return new ObjenesisStd().newInstance(type);
    }

    private static URL[] classpath() {
        final List<URL> urls = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            try {
                urls.add(new File(entry).toURI().toURL());
            } catch (MalformedURLException e) {
                throw new IllegalStateException(entry, e);
            }
        }
        return urls.toArray(URL[]::new);
    }

    /** Loads everything itself, apart from the JDK, and refuses the hidden packages as if their jar were missing. */
    private static final class HidingClassLoader extends URLClassLoader {

        private final List<String> hidden;

        private HidingClassLoader(URL[] urls, List<String> hidden) {
            super(urls, ClassLoader.getPlatformClassLoader());
            this.hidden = hidden;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (hidden.stream().anyMatch(name::startsWith)) {
                throw new ClassNotFoundException(name + " is hidden, as if its plugin were not installed");
            }
            return super.loadClass(name, resolve);
        }
    }
}
