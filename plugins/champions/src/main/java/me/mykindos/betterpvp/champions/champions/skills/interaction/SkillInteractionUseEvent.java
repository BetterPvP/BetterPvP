package me.mykindos.betterpvp.champions.champions.skills.interaction;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseInteractSkillEvent;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The use event an active skill on interactions fires when its input starts it. It is a
 * {@link PlayerUseInteractSkillEvent}, so every listener that gates or watches skill use treats it exactly like a
 * click on a skill still on listeners: disabled skills, slowness, silence and stun, clan safe zones, game and CTF
 * rules, Frenzy, quests, stats and portable classes.
 * <p>
 * {@code SkillListener} calls back into the interaction where it would otherwise run the skill itself: its gate
 * behaviour and costs at {@code HIGH}, and starting it at {@code HIGHEST}. Every step keeps its place in the order, and
 * the {@code MONITOR} listeners only see a use that went ahead.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
public class SkillInteractionUseEvent extends PlayerUseInteractSkillEvent {

    /** The steps of the use that the interaction runs. */
    public interface Use {

        /**
         * @return whether the use goes ahead: its gate behaviour didn't handle it, and its costs are paid
         */
        boolean payCosts();

        /**
         * @return whether the skill started
         */
        boolean activate();
    }

    private final transient Use use;

    public SkillInteractionUseEvent(@NotNull Player player, @NotNull IChampionsSkill skill, int level,
                                    @NotNull Use use) {
        super(player, skill, level);
        this.use = use;
    }

    /** @see Use#payCosts() */
    public boolean payCosts() {
        return use.payCosts();
    }

    /** @see Use#activate() */
    public boolean activate() {
        return use.activate();
    }
}
