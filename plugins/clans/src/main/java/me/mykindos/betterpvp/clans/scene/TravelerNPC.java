package me.mykindos.betterpvp.clans.scene;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.clans.clans.transport.TravelHub;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public class TravelerNPC extends ModeledNPC {

    private final String roleName;
    private final String name;
    private final String modelName;
    private final TravelHub travelHub;

    public TravelerNPC(SceneObjectFactory factory, String roleName, String name, String modelName,
                       TravelHub travelHub) {
        super(factory);
        this.roleName = roleName;
        this.name = name;
        this.modelName = modelName;
        this.travelHub = travelHub;
    }

    @Override
    protected void onInit() {
        super.onInit();

        final ShownModel model = wear(modelName);
        model.setHitboxSize(1.5f);
        model.setAct(Act.IDLE, Clips.loop("idle", 0));

        BoneTagAnchor.addNameplate(this,
                model,
                "head",
                name,
                Component.text(roleName, NamedTextColor.YELLOW));
    }

    @Override
    public void act(Player runner) {
        travelHub.menu(runner, travelHub.getClientManager().search().online(runner)).show(runner);
        new SoundEffect(Sound.ENTITY_VILLAGER_WORK_CARTOGRAPHER).play(runner);
    }
}
