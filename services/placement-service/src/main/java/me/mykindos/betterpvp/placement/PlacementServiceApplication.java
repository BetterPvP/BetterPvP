package me.mykindos.betterpvp.placement;

import me.mykindos.betterpvp.metrics.MetricsExporter;
import me.mykindos.betterpvp.metrics.NatsMetrics;
import me.mykindos.betterpvp.metrics.ServiceMain;

import java.io.IOException;
import java.nio.file.Path;

public final class PlacementServiceApplication {

    private PlacementServiceApplication() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        final Path configPath = Path.of(System.getProperty("placement.config", "config.toml"));
        final PlacementService placement = PlacementService.start(PlacementConfig.load(configPath));
        final MetricsExporter metrics = MetricsExporter.forService("placement-service", System::getenv);
        new NatsMetrics(placement.getConnection()).bindTo(metrics.getRegistry());

        System.out.println("Placement service started using config " + configPath.toAbsolutePath());
        ServiceMain.runUntilStopped("placement-service", () -> {
            placement.close();
            metrics.close();
        });
    }
}
