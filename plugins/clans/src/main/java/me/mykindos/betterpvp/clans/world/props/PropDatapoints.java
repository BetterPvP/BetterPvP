package me.mykindos.betterpvp.clans.world.props;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

/** A decoration that does something. {@link WorldProps} says what each property means. */
@UtilityClass
public class PropDatapoints {

    public static final DatapointType PROP = DatapointType.builder().id("prop").name("Prop").group("General").icon("armor_stand")
            .shape(Shape.PERSPECTIVE).region(WorldProps.PROP_POINT)
            .property(DatapointProperty.id("Identifies this prop to whatever answers its clicks"))
            .property(DatapointProperty.of("type", Kind.TEXT, "Type", "Code behind this prop, if it needs any"))
            .property(DatapointProperty.of("model", Kind.MODEL, "Model", "Model it shows. Without one the prop is invisible"))
            .property(DatapointProperty.of("skin", Kind.MODEL, "Skin", "Model whose bones replace those of the same name").onlyWith("model"))
            .property(DatapointProperty.of("idle", Kind.TEXT, "Resting pose", "Animation played while resting").onlyWith("model"))
            .property(DatapointProperty.of("size", Kind.NUMBER, "Size", "How large the model is rendered").onlyWith("model"))
            .property(DatapointProperty.of("color", Kind.COLOR, "Colour", "Tints the model with hex or a colour name, all of it or bone=colour").onlyWith("model"))
            .property(DatapointProperty.of("hitbox", Kind.NUMBER, "Click size", "How big the prop is to click"))
            .property(DatapointProperty.of("name", Kind.TEXT, "Name", "Label floating above the prop"))
            .property(DatapointProperty.of("subtitle", Kind.TEXT, "Subtitle", "Smaller line above the label"))
            .property(DatapointProperty.of("bone", Kind.TEXT, "Bone", "Model bone the label follows").onlyWith("model"))
            .property(DatapointProperty.of("interact", Kind.TEXT, "On click", "What right-clicking this prop opens"))
            .property(DatapointProperty.of("interact_animation", Kind.TEXT, "Click animation", "Animation played when clicked").onlyWith("interact"))
            .property(DatapointProperty.of("radius", Kind.NUMBER, "Radius", "How close a player must be for sounds and particles to run"))
            .property(DatapointProperty.of("sound", Kind.TEXT, "Sound", "Ambient sound, replayed on a beat"))
            .property(DatapointProperty.of("sound_interval", Kind.WHOLE_NUMBER, "Sound interval", "Ticks between plays").onlyWith("sound"))
            .property(DatapointProperty.of("sound_volume", Kind.NUMBER, "Sound volume", "Ambient sound volume").onlyWith("sound"))
            .property(DatapointProperty.of("sound_pitch", Kind.NUMBER, "Sound pitch", "Ambient sound pitch").onlyWith("sound"))
            .property(DatapointProperty.of("particle", Kind.PARTICLE, "Particle", "Ambient particle, emitted on a beat"))
            .property(DatapointProperty.of("particle_interval", Kind.WHOLE_NUMBER, "Particle interval", "Ticks between puffs").onlyWith("particle"))
            .property(DatapointProperty.of("particle_count", Kind.WHOLE_NUMBER, "Particle count", "Particles per puff").onlyWith("particle"))
            .property(DatapointProperty.of("particle_spread", Kind.NUMBER, "Particle spread", "How far they scatter").onlyWith("particle"))
            .property(DatapointProperty.of("particle_height", Kind.NUMBER, "Particle height", "Height they come from").onlyWith("particle"))
            .property(DatapointProperty.of("spin", Kind.SIGNED_NUMBER, "Spin", "Degrees per second it turns on the spot"))
            .property(DatapointProperty.of("bob", Kind.NUMBER, "Bob", "How far the prop floats up and down"))
            .property(DatapointProperty.of("bob_period", Kind.NUMBER, "Bob time", "Seconds one full bob takes").onlyWith("bob"))
            .build();
}
