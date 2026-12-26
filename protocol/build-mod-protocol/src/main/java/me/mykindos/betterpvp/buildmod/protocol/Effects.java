package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/** The models that show next to nothing until an animation plays, such as an explosion. */
@Value
public class Effects {

    List<String> models;
}
