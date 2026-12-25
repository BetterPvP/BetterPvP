package me.mykindos.betterpvp.core.framework.statusbar;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFont;
import me.mykindos.betterpvp.core.utilities.model.display.actionbar.ActionBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * The action bar of a player: the frame around the hotbar while they can fight, with whatever message the action bar
 * had queued centred above it, and only the message otherwise.
 */
public class StatusBar extends ActionBar {

    // The palette of a player with no tinting effect. The pack's fill makes the Armoury red out of the base.
    private static final HealthBarPalette DEFAULT_PALETTE = new HealthBarPalette(
            TextColor.color(216, 67, 46),
            TextColor.color(240, 192, 64),
            TextColor.color(92, 23, 19));

    private final EntityHealthService healthService;
    private final EnergyService energyService;
    private final CombatFeaturesService combatFeaturesService;
    private final EffectManager effectManager;
    private final Function<Player, SkillSlots> skills;
    private final HealthTrail trail = new HealthTrail();

    StatusBar(EntityHealthService healthService, EnergyService energyService, CombatFeaturesService combatFeaturesService,
              EffectManager effectManager, Function<Player, SkillSlots> skills) {
        this.healthService = healthService;
        this.energyService = energyService;
        this.combatFeaturesService = combatFeaturesService;
        this.effectManager = effectManager;
        this.skills = skills;
    }

    @Override
    public void show(Gamer gamer) {
        cleanUp();

        final Component queued = pollQueued(gamer);
        final Player viewer = gamer.getPlayer();
        final Component component = shouldDrawHud(viewer) ? renderHud(viewer, queued) : queued;

        sendActionBar(gamer, component);
    }

    /** The next queued action-bar message, or {@link #EMPTY} if nothing is waiting. */
    private Component pollQueued(Gamer gamer) {
        final Component queued;
        synchronized (lock) {
            queued = hasElementsQueued() ? nextComponent(gamer) : EMPTY;
        }
        return queued == null ? EMPTY : queued;
    }

    /** The combat HUD shows only for a present, vulnerable player with combat features active. */
    private boolean shouldDrawHud(Player viewer) {
        return viewer != null && !viewer.getGameMode().isInvulnerable() && combatFeaturesService.isActive(viewer);
    }

    private Component renderHud(Player viewer, Component queued) {
        final double health = healthService.getHealth(viewer);
        final double maxHealth = healthService.getMaxHealth(viewer);
        final StatusBarView view = StatusBarView.builder()
                .health(health)
                .maxHealth(maxHealth)
                .bonusHealth(healthService.getBonusHealth(viewer))
                .trail(trail.update(Math.min(1, health / maxHealth), maxHealth, System.currentTimeMillis()))
                .palette(resolveHealthPalette(viewer))
                .mana(energyService.getEnergy(viewer.getUniqueId()))
                .maxMana(energyService.getMaxEnergy())
                .skills(skills.apply(viewer))
                .build();
        return StatusBarFrame.draw(view, queued, UtilFont.componentWidth(Translations.render(queued, viewer.locale())));
    }

    // The active health palette: the highest-priority tinting effect the viewer has (Poison → green,
    // Vulnerability → purple-grey, ...), or the default red palette when none is active. We walk the
    // pre-sorted tinting types and return the first one the viewer actually has, so the hot path is a
    // tiny short-circuiting loop rather than a full scan of every registered effect.
    private HealthBarPalette resolveHealthPalette(Player viewer) {
        for (EffectType type : tintingTypes()) {
            if (effectManager.hasEffect(viewer, type)) {
                return ((HealthBarTint) type).healthBarTint();
            }
        }
        return DEFAULT_PALETTE;
    }

    // The tinting effect types, highest priority first. Resolved once from the static EffectTypes
    // registry (fully populated long before the HUD renders) and cached — the set never changes at
    // runtime. The race on first render is benign: the computation is idempotent.
    private static volatile List<EffectType> tintingTypes;

    private static List<EffectType> tintingTypes() {
        List<EffectType> cached = tintingTypes;
        if (cached == null) {
            cached = EffectTypes.getEffectTypes().stream()
                    .filter(type -> type instanceof HealthBarTint)
                    .sorted(Comparator.comparingInt(type -> -((HealthBarTint) type).tintPriority()))
                    .toList();
            tintingTypes = cached;
        }
        return cached;
    }

    private void sendActionBar(Gamer gamer, Component component) {
        // Resolve any translatable nodes (e.g. cooldown ability names) into the recipient's locale
        // server-side so they never display untranslated/as raw keys.
        final Player player = Bukkit.getPlayer(UUID.fromString(gamer.getUuid()));
        if (player != null) {
            player.sendActionBar(Translations.render(component, player.locale()));
        }
    }
}
