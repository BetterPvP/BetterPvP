package me.mykindos.betterpvp.shops.npc.impl;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.utilities.model.Actor;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public class Shopkeeper3NPC extends ModeledNPC implements Actor {

    private final ShopManager shopManager;
    private final String shopName;
    private final String shopkeeperName;
    private final String skinBlueprint;
    private ShownModel model;

    public Shopkeeper3NPC(SceneObjectFactory factory, ShopManager shopManager, String shopName, String shopkeeperName, String skinBlueprint) {
        super(factory);
        this.shopManager = shopManager;
        this.shopName = shopName;
        this.shopkeeperName = shopkeeperName;
        this.skinBlueprint = skinBlueprint;
    }

    @Override
    protected void onInit() {
        super.onInit();
        this.model = wear("scene_market_1", skinBlueprint);
        this.model.setHitboxSize(1.5f);
        this.model.setAct(Act.IDLE, Clips.loop("vendor_stand_2", 0));

        BoneTagAnchor.addNameplate(this,
                this.model,
                "head",
                shopkeeperName,
                Component.text(shopName, NamedTextColor.YELLOW));
    }

    @Override
    public void act(Player runner) {
        // Open
        this.shopManager.showShopMenu(runner, shopName);

        // VFX
        this.model.getAnimations().play(Clips.of("vendor_stand_2_interact", 0.5, 3, 1.0, false));

        // SFX
        new SoundEffect(Sound.ENTITY_VILLAGER_YES).play(runner);
    }
}
