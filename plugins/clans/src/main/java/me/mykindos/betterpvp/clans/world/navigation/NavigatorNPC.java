package me.mykindos.betterpvp.clans.world.navigation;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.behavior.ViewerTagBehavior;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.utilities.model.Actor;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The dockhand who opens the world map. Above their name stand the heads of friends gathering a crew, one row per
 * viewer, which also points the way there from close by.
 */
public class NavigatorNPC extends ModeledNPC implements Actor {

    private static final double HEADS_HEIGHT = 1.4;

    private final Plugin plugin;
    private final Consumer<Player> onClick;
    private final Function<Player, @Nullable Component> heads;
    private ShownModel model;

    /** @param heads the captains to show a player above the name tag, or null for none */
    public NavigatorNPC(SceneObjectFactory factory, Plugin plugin, Consumer<Player> onClick,
                        Function<Player, @Nullable Component> heads) {
        super(factory);
        this.plugin = plugin;
        this.onClick = onClick;
        this.heads = heads;
    }

    @Override
    protected void onInit() {
        super.onInit();
        this.model = wear("scene_market_1", "skin_dock_1_navigator");
        this.model.setHitboxSize(1.5f);
        this.model.setAct(Act.IDLE, Clips.loop("vendor_stand_2", 0));

        BoneTagAnchor.addNameplate(this,
                this.model,
                "head",
                "Nigel",
                Component.text("Navigator", NamedTextColor.YELLOW));
        addBehavior(new ViewerTagBehavior(plugin, new BoneTagAnchor(this.model, "head"), new Vector(0, HEADS_HEIGHT, 0),
                heads, NavigatorNPC::asWaypoint));
    }

    /** Shrinks the text to a point, since the pack's shader lays the row out from where that point is on the screen. */
    private static void asWaypoint(TextDisplay display) {
        display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.01f), new Quaternionf()));
        display.setViewRange(4);
    }

    @Override
    public void act(Player runner) {
        onClick.accept(runner);

        // VFX
        this.model.getAnimations().play(Clips.of("vendor_stand_1_interact", 0.2, 0.1, 1.0, false));

        // SFX
        new SoundEffect(Sound.ENTITY_VILLAGER_YES).play(runner);
    }
}
