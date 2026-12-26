package me.mykindos.betterpvp.shops.npc.impl.attuner;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.behavior.ModelScriptDispatcher;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.attunement.GuiAttunement;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.utilities.model.Actor;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.shops.Shops;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public class AttunerNPC extends ModeledNPC implements Actor {

    private final RuneSlotDistributionRegistry runeDistributionRegistry;
    private final ItemFactory itemFactory;
    private final Shops plugin;
    private final Provider<ModelScriptDispatcher> dispatcher;
    private final String roleName;
    private final String shopkeeperName;
    private final String skinBlueprint;
    private ShownModel model;

    public AttunerNPC(Shops plugin, SceneObjectFactory factory, Provider<ModelScriptDispatcher> dispatcher, RuneSlotDistributionRegistry runeDistributionRegistry, ItemFactory itemFactory, String roleName, String shopkeeperName, String skinBlueprint) {
        super(factory);
        this.plugin = plugin;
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
        this.model = wear("scene_blacksmith_5_interactive", skinBlueprint);
        this.model.setHitboxSize(1.5f);
        this.model.setAct(Act.IDLE, Clips.loop("idle", 0));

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
        this.model.getAnimations().play(Clips.of("interact", 0.5, 3, 1.2, false));

        // SFX
        new SoundEffect(Sound.ENTITY_VILLAGER_YES).play(runner);
    }
}
