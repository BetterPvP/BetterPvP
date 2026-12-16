package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Chain of Souls (CLANS-304), the skill-specific override of Soul Bonds: the toggle, its energy, its melee healing and
 * how much health moves are Soul Bonds'. Each pulse the bond feeds {@code 1 + extra} allies instead of one: the most
 * hurt, then the next most hurt, each from whoever is healthiest by then.
 * <p>
 * Soul Bonds doesn't keep a fixed set of linked allies; it moves health between everyone in its radius, from the
 * healthiest to the most hurt. "Links one extra ally" is one extra ally fed each pulse.
 * <p>
 * Only the player with the crystal in their armour gets this; everyone else's Soul Bonds is Soul Bonds.
 */
public class ChainOfSoulsInteraction extends WrappingSkillInteraction<SoulBonds> {

    /** How many allies the bond feeds each pulse. */
    @Getter
    private final int links;
    private final List<SkillInteraction<SoulBonds>> background;

    public ChainOfSoulsInteraction(@NotNull SoulBondsInteraction soulBonds, int extraAllies) {
        super(soulBonds);
        this.links = 1 + extraAllies;
        this.background = soulBonds.linking(links);
    }

    @Override
    public @NotNull List<SkillInteraction<SoulBonds>> getBackground() {
        return background;
    }
}
