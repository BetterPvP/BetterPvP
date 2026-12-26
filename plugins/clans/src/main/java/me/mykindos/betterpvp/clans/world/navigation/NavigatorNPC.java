package me.mykindos.betterpvp.clans.world.navigation;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.utilities.model.Actor;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/**
 * The dockhand who puts you aboard.
 * <p>
 * The navigator no longer decides where you are going — that is the helm's job, once you have a crew. All this does is
 * get you onto the ship it is tied to, which is why it takes an action rather than a list of destinations.
 */
public class NavigatorNPC extends ModeledNPC implements Actor {

    private final Consumer<Player> onBoard;
    private ShownModel model;

    public NavigatorNPC(SceneObjectFactory factory, Consumer<Player> onBoard) {
        super(factory);
        this.onBoard = onBoard;
    }

    @Override
    protected void onInit() {
        super.onInit();
        this.model = wear("scene_market_1", "skin_navigator");
        this.model.setHitboxSize(1.5f);
        this.model.setAct(Act.IDLE, Clips.loop("vendor_stand_2", 0));

        BoneTagAnchor.addNameplate(this,
                this.model,
                "head",
                "Nigel",
                Component.text("Navigator", NamedTextColor.YELLOW));
    }

    @Override
    public void act(Player runner) {
        onBoard.accept(runner);

        // VFX
        this.model.getAnimations().play(Clips.of("vendor_stand_1_interact", 0.2, 0.1, 1.0, false));

        // SFX
        new SoundEffect(Sound.ENTITY_VILLAGER_YES).play(runner);
    }
}
