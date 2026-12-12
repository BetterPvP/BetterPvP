package me.mykindos.betterpvp.core.trade;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How long, in seconds, a trade request lasts, a negotiation may run, and both sides have to acknowledge.
 */
@Value
public class TradeConfig {

    int negotiationSeconds;
    int acknowledgeSeconds;
    int requestSeconds;

    public static TradeConfig read(ExtendedYamlConfiguration config) {
        return new TradeConfig(
                config.getOrSaveInt("trade.negotiation-seconds", 120),
                config.getOrSaveInt("trade.acknowledge-seconds", 5),
                config.getOrSaveInt("trade.request-seconds", 60));
    }

}
