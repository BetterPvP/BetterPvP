package me.mykindos.betterpvp.shops.npc.impl.attuner;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.scene.behavior.ModelEngineScriptDispatcher;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.animation.ModelState;
import com.ticxo.modelengine.api.animation.handler.AnimationHandler;
import com.ticxo.modelengine.api.model.ActiveModel;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.attunement.GuiAttunement;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.utilities.ModelEngineHelper;
import me.mykindos.betterpvp.core.utilities.model.Actor;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.shops.Shops;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class AttunerNPC extends ModeledNPC implements Actor {

    private final RuneSlotDistributionRegistry runeDistributionRegistry;
    private final ItemFactory itemFactory;
    private final Shops plugin;
    private final Provider<ModelEngineScriptDispatcher> dispatcher;
    private final String roleName;
    private final String shopkeeperName;
    private final String skinBlueprint;
    private ActiveModel model;

    public AttunerNPC(SceneObjectFactory factory, Provider<ModelEngineScriptDispatcher> dispatcher, RuneSlotDistributionRegistry runeDistributionRegistry, ItemFactory itemFactory, String roleName, String shopkeeperName, String skinBlueprint) {
        super(factory);
        this.plugin = JavaPlugin.getPlugin(Shops.class);
        this.dispatcher = dispatcher;
        this.runeDistributionRegistry = runeDistributionRegistry;
        this.itemFactory = itemFactory;
        this.roleName = roleName;
        this.shopkeeperName = shopkeeperName;
        this.skinBlueprint = skinBlueprint;
    }

    @Override
    protected void onInit() {
        super.onInit();
        this.model = ModelEngineAPI.createActiveModel("scene_blacksmith_5_interactive");
        this.model.setHitboxScale(1.5);
        this.model.getAnimationHandler().setDefaultProperty(new AnimationHandler.DefaultProperty(ModelState.IDLE, "idle", 0, 0, 1));
        this.getModeledEntity().addModel(model, true);
        ModelEngineHelper.remapModel(this.model, ModelEngineAPI.getBlueprint(skinBlueprint));

        BoneTagAnchor.addNameplate(this,
                this.model,
                "head",
                shopkeeperName,
                Component.text(roleName, NamedTextColor.YELLOW));

        this.addBehavior(new AttunerScriptBehavior(this, plugin, this.model, dispatcher.get()));
    }

    @Override
    public void act(Player runner) {
        // Open
        new GuiAttunement(runner, itemFactory, runeDistributionRegistry).show(runner);

        // VFX
        this.model.getAnimationHandler().playAnimation("interact", 0.5, 3, 1.2, false);

        // SFX
        new SoundEffect(Sound.ENTITY_VILLAGER_YES).play(runner);
    }
}
