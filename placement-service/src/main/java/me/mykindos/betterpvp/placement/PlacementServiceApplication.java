package me.mykindos.betterpvp.placement;

import me.mykindos.betterpvp.metrics.MetricsExporter;
import me.mykindos.betterpvp.metrics.NatsMetrics;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;

public final class PlacementServiceApplication {

    private PlacementServiceApplication() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        final Path configPath = Path.of(System.getProperty("placement.config", "config.toml"));
        final PlacementService placement = PlacementService.start(PlacementConfig.load(configPath));
        final MetricsExporter metrics = MetricsExporter.forService("placement-service");
        new NatsMetrics(placement.getConnection()).bindTo(metrics.getRegistry());

        final CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            placement.close();
            metrics.close();
            stopped.countDown();
        }, "placement-shutdown"));
        System.out.println("Placement service started using config " + configPath.toAbsolutePath());
        stopped.await();
    }
}
