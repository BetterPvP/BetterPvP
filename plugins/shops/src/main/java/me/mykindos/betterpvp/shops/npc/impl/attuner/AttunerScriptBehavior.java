package me.mykindos.betterpvp.shops.npc.impl.attuner;

import dev.brauw.golem.api.PlayingAnimation;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.scene.behavior.ModelScriptBehavior;
import me.mykindos.betterpvp.core.scene.behavior.ModelScriptDispatcher;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.shops.Shops;
import org.bukkit.Location;
import org.bukkit.Sound;

public class AttunerScriptBehavior extends ModelScriptBehavior {

    private final AttunerNPC attunerNPC;
    private final Shops plugin;

    public AttunerScriptBehavior(AttunerNPC attunerNPC, Shops plugin, ShownModel model, ModelScriptDispatcher dispatcher) {
        super(model, dispatcher);
        this.attunerNPC = attunerNPC;
        this.plugin = plugin;
    }

    @Override
    public boolean acceptsScript(PlayingAnimation playing, String script) {
        return playing.getAnimation().getName().equals("idle") && getModel().getAnimations().playing().size() == 1;
    }

    @Override
    public void onScript(PlayingAnimation playing, String script) {
        switch (script) {
            case "sharpen" -> playSharpen();
        }
    }

    private void playSharpen() {
        Location location = attunerNPC.getEntity().getLocation();
        UtilServer.repeatTask(plugin, ticks -> {
            if (ticks < 8) {
                new SoundEffect(Sound.ENTITY_VILLAGER_WORK_WEAPONSMITH, 2f, 0.03f).play(location);
            }

            if (ticks == 6) { // last
                new SoundEffect("betterpvp", "mob.bandit.slashhita", 2f, 0.2f).play(location);
            }
            return true;
        }, 10, 1L);
    }
}
