package me.mykindos.betterpvp.core.framework.adapter;


import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Builds a feature only when the named plugin is installed. {@code FeatureRegistry} reads it on feature classes alone,
 * so a class the feature takes is gated through its feature and carries none of its own.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Repeatable(PluginAdapters.class)
public @interface PluginAdapter {

    /**
     * The name of the plugin that this adapter is for.
     * @return The name of the plugin that this adapter is for.
     */
    String value();

}
