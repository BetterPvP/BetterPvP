package me.mykindos.betterpvp.shops.npc.impl.reforger;

import dev.brauw.golem.api.PlayingAnimation;
import dev.brauw.golem.api.ShownBone;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.scene.behavior.ModelScriptBehavior;
import me.mykindos.betterpvp.core.scene.behavior.ModelScriptDispatcher;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.shops.Shops;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.util.Vector;

public class ReforgerScriptBehavior extends ModelScriptBehavior {

    private final ReforgerNPC reforgerNPC;
    private final Shops plugin;

    public ReforgerScriptBehavior(ReforgerNPC reforgerNPC, Shops plugin, ShownModel model, ModelScriptDispatcher dispatcher) {
        super(model, dispatcher);
        this.plugin = plugin;
        this.reforgerNPC = reforgerNPC;
    }

    @Override
    public boolean acceptsScript(PlayingAnimation playing, String script) {
        return playing.getAnimation().getName().equals("idle") && getModel().getAnimations().playing().size() == 1;
    }

    @Override
    public void onScript(PlayingAnimation playing, String script) {
        switch (script) {
            case "head_hit" -> playHeadHit();
            case "sweat_throw" -> playSweatThrow();
            case "anvil_hit" -> playAnvilHit();
        }
    }

    private void playHeadHit() {
        final Location location = reforgerNPC.getEntity().getLocation();
        new SoundEffect(Sound.ENTITY_PLAYER_SMALL_FALL, 2f, 0.05f).play(location);
        final Location headLocation = this.getModel().getBone("head").flatMap(ShownBone::getLocation).orElseThrow();
        headLocation.add(location.getDirection().multiply(0.1));

        Particle.SPLASH.builder()
                .location(headLocation)
                .receivers(60)
                .count(10)
                .spawn();
    }

    private void playSweatThrow() {
        final Location location = reforgerNPC.getEntity().getLocation();
        new SoundEffect(Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.8f, 0.05f).play(location);

        UtilServer.runTaskLater(plugin, () -> {
            new SoundEffect(Sound.ENTITY_PLAYER_SPLASH, 2f, 0.05f).play(location);
            final Vector offset = location.getDirection().clone().multiply(-1);
            offset.rotateAroundY(Math.toRadians(-25));

            Location splashLoc = location.clone().add(offset);
            Particle.SPLASH.builder()
                    .location(splashLoc.toLocation(location.getWorld()))
                    .receivers(60)
                    .count(15)
                    .spawn();
        }, 5L);
    }

    private void playAnvilHit() {
        new SoundEffect(Sound.BLOCK_ANVIL_PLACE, 1.5f, 0.025f).play(reforgerNPC.getEntity().getLocation());
    }
}
