package me.mykindos.betterpvp.core.framework.metrics;

import java.util.stream.IntStream;

/**
 * A process that starts like a server and then idles, for {@link IdleHeapTest}. It keeps {@code args[0]} MB, drops as
 * much again once Java has moved it to the old generation, and prints the heap it reports in MB, before and after idling.
 */
public final class IdleHeap {

    private static final int OBJECTS_PER_MB = 1024;

    private static byte[][] kept;
    private static byte[][] dropped;

    private IdleHeap() {
    }

    public static void main(String[] args) throws InterruptedException {
        final int objects = Integer.parseInt(args[0]) * OBJECTS_PER_MB;
        final ServerMetrics metrics = new ServerMetrics(null, null, null);
        kept = new byte[objects][];
        dropped = new byte[objects][];
        // Side by side, so no part of the heap holds only garbage
        IntStream.range(0, objects).forEach(i -> {
            kept[i] = new byte[1000];
            dropped[i] = new byte[1000];
        });
        System.gc();
        System.out.println(reported(metrics));
        dropped = null;

        Thread.sleep(Long.parseLong(args[1]));
        System.out.println(reported(metrics));
        // The logger's thread would keep the process alive
        System.exit(0);
    }

    private static long reported(ServerMetrics metrics) {
        return metrics.getPostGcHeapBytes() / 1024 / 1024;
    }
}
