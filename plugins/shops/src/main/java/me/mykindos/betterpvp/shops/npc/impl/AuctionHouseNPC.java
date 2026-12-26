package me.mykindos.betterpvp.shops.npc.impl;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.utilities.model.Actor;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;
import me.mykindos.betterpvp.shops.auctionhouse.menu.AuctionHouseMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public class AuctionHouseNPC extends ModeledNPC implements Actor {

    private final AuctionManager auctionManager;
    private final String roleName;
    private final String shopkeeperName;
    private final String skinBlueprint;
    private ShownModel model;

    public AuctionHouseNPC(SceneObjectFactory factory, AuctionManager auctionManager, String roleName, String shopkeeperName, String skinBlueprint) {
        super(factory);
        this.auctionManager = auctionManager;
        this.roleName = roleName;
        this.shopkeeperName = shopkeeperName;
        this.skinBlueprint = skinBlueprint;
    }

    @Override
    protected void onInit() {
        super.onInit();
        this.model = wear("scene_market_4", skinBlueprint);
        this.model.setHitboxSize(1.5f);
        this.model.setAct(Act.IDLE, Clips.loop("vendor_books", 0));

        BoneTagAnchor.addNameplate(this,
                this.model,
                "head",
                shopkeeperName,
                Component.text(roleName, NamedTextColor.YELLOW));
    }

    @Override
    public void act(Player runner) {
        // Open
        new AuctionHouseMenu(auctionManager).show(runner);

        // SFX
        new SoundEffect(Sound.ENTITY_VILLAGER_YES).play(runner);
    }
}
