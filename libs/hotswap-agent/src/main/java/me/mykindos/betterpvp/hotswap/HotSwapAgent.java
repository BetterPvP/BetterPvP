package me.mykindos.betterpvp.hotswap;

import java.io.IOException;
import java.lang.instrument.Instrumentation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Watches a folder, given as the agent's argument, for jars to swap in. deploy/dev.sh puts them in a folder named
 * {@code request} there, and reads the answer from the file {@code result}.
 */
public final class HotSwapAgent {

    private HotSwapAgent() {
    }

    public static void premain(String folder, Instrumentation instrumentation) throws IOException {
        final Path root = Path.of(folder);
        Files.createDirectories(root);
        // deploy/dev/box.sh sends nothing while this is there, and the server can have stopped during a swap
        delete(root.resolve("working"));
        final ClassSwapper swapper = new ClassSwapper(instrumentation);
        Thread.ofPlatform().daemon().name("hotswap").start(() -> watch(root, swapper));
    }

    private static void watch(Path root, ClassSwapper swapper) {
        final Path request = root.resolve("request");
        final Path working = root.resolve("working");
        while (true) {
            try {
                Thread.sleep(250);
                if (Files.isDirectory(request)) {
                    // Out of the way of a request that arrives during this one
                    Files.move(request, working);
                    answer(root, answerTo(working, swapper));
                }
            } catch (InterruptedException e) {
                return;
            } catch (IOException e) {
                System.err.println("[hotswap] " + e);
            }
        }
    }

    private static String answerTo(Path request, ClassSwapper swapper) throws IOException {
        final List<Path> jars;
        try (Stream<Path> files = Files.list(request)) {
            jars = files.filter(file -> file.toString().endsWith(".jar")).sorted().toList();
        }
        String answer;
        try {
            answer = "ok: " + swapper.swap(jars);
        } catch (SwapException e) {
            answer = "FAIL: " + e.getMessage();
        } catch (Exception | LinkageError e) {
            answer = "FAIL: " + e;
        }
        delete(request);
        return answer;
    }

    private static void delete(Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        final List<Path> inside;
        try (Stream<Path> files = Files.walk(folder)) {
            inside = files.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path file : inside) {
            Files.delete(file);
        }
    }

    private static void answer(Path root, String text) throws IOException {
        System.out.println("[hotswap] " + text);
        // Moved into place, so a reader never sees half of it
        final Path written = Files.writeString(root.resolve("result.tmp"), text + "\n");
        Files.move(written, root.resolve("result"), StandardCopyOption.REPLACE_EXISTING);
    }
}
