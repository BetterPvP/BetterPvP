package me.mykindos.betterpvp.clans.world.camp.settler;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.behavior.TagBehavior;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Dresses a camp NPC that looks like a settler without being one on the roster, such as the Steward or a candidate
 * waiting at the Dock: the look's model, or the default one while it is not installed, and a nameplate.
 */
@Singleton
public class SettlerModels {

    private final SettlerConfig config;
    private final Models models;

    @Inject
    SettlerModels(@NotNull SettlerConfig config, @NotNull Models models) {
        this.config = config;
        this.models = models;
    }

    /** Puts {@code look} on {@code npc} with a nameplate. Call from a decorator, so it is redone each time it spawns. */
    public void dress(@NotNull ModeledNPC npc, @NotNull SettlerLook look, @NotNull Component name,
                      @NotNull Component role) {
        final ShownModel model = model(npc, look);
        if (model != null) {
            BoneTagAnchor.addNameplate(npc, model, "head", name, role);
        } else {
            TagBehavior.addNameplate(npc, name, role);
        }
    }

    private @Nullable ShownModel model(@NotNull ModeledNPC npc, @NotNull SettlerLook wanted) {
        final boolean installed = models.exists(wanted.getModel())
                && (wanted.getSkin() == null || models.exists(wanted.getSkin()));
        final SettlerLook look = installed ? wanted : config.defaultLook();
        if (!models.exists(look.getModel())) {
            return null;
        }
        final ShownModel model = npc.wear(look.getModel());
        model.setSize((float) look.getSize());
        model.setHitboxSize((float) (1.5 / look.getSize()));
        model.setAct(Act.IDLE, Clips.loop(look.getIdleAnimation(), 0));
        if (look.getSkin() != null) {
            model.setSkin(look.getSkin());
            npc.speakAs(look.getSkin());
        }
        return model;
    }
}
