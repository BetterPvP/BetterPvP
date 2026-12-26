package me.mykindos.betterpvp.buildmod;

import java.util.Locale;
import java.util.Map;
import lombok.Getter;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Sets a property that says how many times as large or fast something is. 1 is in the middle, and isn't written down. */
final class FactorSlider extends AbstractSliderButton {

    private static final double LEAST = 0.1;

    @Getter
    private final Component name;
    private final Map<String, String> properties;
    private final String key;
    private final double most;

    FactorSlider(int width, int height, Component name, Map<String, String> properties, String key, double most) {
        super(0, 0, width, height, CommonComponents.EMPTY, 0);
        this.name = name;
        this.properties = properties;
        this.key = key;
        this.most = most;
        this.value = placeOf(factorOf(properties, key));
        updateMessage();
    }

    static double factorOf(Map<String, String> properties, String key) {
        return Double.parseDouble(properties.getOrDefault(key, "1"));
    }

    /** Each half counts in times and not in steps, so that 0.5 is as far from 1 as 2 would be with as much room. */
    private double placeOf(double factor) {
        return Math.clamp(factor < 1 ? 0.5 - Math.log(factor) / Math.log(LEAST) / 2 : 0.5 + Math.log(factor) / Math.log(most) / 2, 0, 1);
    }

    private double factor() {
        final double factor = value < 0.5 ? Math.pow(LEAST, 1 - 2 * value) : Math.pow(most, 2 * value - 1);
        return Math.round(factor * 10) / 10.0;
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.literal(String.format(Locale.ROOT, "x%.1f", factorOf(properties, key))));
    }

    @Override
    protected void applyValue() {
        if (factor() == 1) {
            properties.remove(key);
        } else {
            properties.put(key, String.valueOf(factor()));
        }
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        return Component.empty().append(name).append(" ").append(getMessage());
    }
}
