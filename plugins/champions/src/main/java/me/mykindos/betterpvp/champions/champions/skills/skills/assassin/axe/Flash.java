package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.data.FlashData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.OptionalDouble;

/**
 * Flash: its config, description and charge display. What it does is {@link FlashInteraction}. A player's charges
 * are kept in the actor scope from when they equip it until they unequip it or quit; they survive death, as they
 * always did.
 */
@Singleton
@SkillTags(SkillTag.MOVEMENT)
public class Flash extends Skill {

    /** The player's charges, while they have Flash equipped. */
    static final ActorKey<FlashData> CHARGES = ActorKey.keptOnDeath("flash:charges");

    private final ActorStateStore state;

    // Action bar
    private final PermanentComponent actionBarComponent = new PermanentComponent(gamer -> {
        final Player player = gamer.getPlayer();
        final FlashData flashData = player == null ? null : getState().get(player.getUniqueId(), CHARGES).orElse(null);
        // Only display charges in hotbar if holding the weapon
        if (player == null || flashData == null || !isHolding(player)) {
            return null; // Skip if not online or not charging
        }

        final int maxCharges = getMaxCharges(player, getLevel(player));
        final int newCharges = flashData.getCharges();

        return Component.empty().color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                .append(getDisplayName())
                .append(Component.text(" "))
                .append(Component.text("\u25A0".repeat(Math.max(0, newCharges))).color(NamedTextColor.GREEN))
                .append(Component.text("\u25A0".repeat(Math.max(0, maxCharges - newCharges))).color(NamedTextColor.RED));
    });

    private int baseMaxCharges;

    private int chargeIncreasePerLevel;

    private double baseRechargeSeconds;

    private double rechargeReductionPerLevel;
    private double teleportDistance;

    @Inject
    Flash(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    private ActorStateStore getState() {
        return state;
    }

    @Override
    public OptionalDouble getChargeWait(Player player) {
        final boolean charged = state.get(player.getUniqueId(), CHARGES).filter(data -> data.getCharges() > 0).isPresent();
        return charged ? OptionalDouble.of(0) : OptionalDouble.empty();
    }

    @Override
    public String getName() {
        return "Flash";
    }

    @Override
    public Component[] getDescription(int level) {
        Component dist = getValueComponent(this::getTeleportDistance, level, 0);
        Component charges = getValueComponent(SkillStat.CHARGES, this::getMaxCharges, level, 0);
        Component recharge = getValueComponent(SkillStat.COOLDOWN, this::getRechargeSeconds, level);
        return Translations.componentLines(
                "champions.skill.assassin.flash.description",
                dist,
                charges,
                recharge
        );
    }

    int getMaxCharges(int level) {
        return baseMaxCharges + ((level - 1) * chargeIncreasePerLevel);
    }

    /**
     * @return the most charges the player can hold at {@code level}, with anything raising the cap applied
     */
    int getMaxCharges(Player player, int level) {
        return (int) stat(player, SkillStat.CHARGES, getMaxCharges(level));
    }

    double getRechargeSeconds(int level) {
        return baseRechargeSeconds - ((level - 1) * rechargeReductionPerLevel);
    }

    double getTeleportDistance(int level) {
        return teleportDistance;
    }

    @Override
    public void loadSkillConfig() {
        baseMaxCharges = getConfig("baseMaxCharges", 5, Integer.class);
        chargeIncreasePerLevel = getConfig("chargeIncreasePerLevel", 0, Integer.class);
        baseRechargeSeconds = getConfig("baseRechargeSeconds", 10.0, Double.class);
        rechargeReductionPerLevel = getConfig("rechargeReductionPerLevel", 1.0, Double.class);
        teleportDistance = getConfig("teleportDistance", 5.0, Double.class);
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public boolean displayWhenUsed() {
        return false;
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        state.remove(player.getUniqueId(), CHARGES);
        gamer.getActionBar().remove(actionBarComponent);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        if (state.get(player.getUniqueId(), CHARGES).isEmpty()) {
            state.set(player.getUniqueId(), CHARGES, new FlashData());
        }
        gamer.getActionBar().add(900, actionBarComponent);
    }
}
