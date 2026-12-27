package me.mykindos.betterpvp.core.combat.weapon.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.combat.combatlog.events.PlayerCombatLogEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.events.items.SpecialItemLootEvent;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

@Singleton
@CustomLog
public class WeaponListener implements Listener {

    private final ItemFactory itemFactory;
    private final CooldownManager cooldownManager;
    private final EnergyService energyService;

    @Inject
    WeaponListener(ItemFactory itemFactory, CooldownManager cooldownManager, EnergyService energyService) {
        this.itemFactory = itemFactory;
        this.cooldownManager = cooldownManager;
        this.energyService = energyService;
    }

    @EventHandler
    public void onSpecialItemDrop(SpecialItemLootEvent event) {
        final ItemInstance item = event.getItemInstance();
        if (!item.getRarity().isImportant() || !(item.getBaseItem() instanceof WeaponItem)) {
            return;
        }

        final String clazzName = item.getBaseItem().getClass().getSimpleName();
        final Component name = item.getView().getName();
        final String sourceId = event.getSource().getId();
        final String sourceDisplay = event.getSource().getDisplayName();
        final ItemStack hoverStack = item.getView().get();
        // Per recipient: the hover ItemStack is rendered into each viewer's locale before the hover is built.
        UtilMessage.broadcastLocalized(locale -> Component.text("Announcement> ", NamedTextColor.BLUE)
                .append(event.getSource().getDisplay().color(NamedTextColor.RED)
                        .append(Component.text(" dropped a legendary ", NamedTextColor.GRAY))
                        .append(name.hoverEvent(Translations.renderItemStack(hoverStack, locale)))));
        log.info("A legendary weapon was dropped by {}! ({})", sourceDisplay, clazzName)
                .addLocationContext(event.getLocation())
                .addContext("Source", sourceId).submit();

        new SoundEffect(Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.8f, 2.0f).play(event.getLocation());
        new SoundEffect(Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.2f, 2.0f).play(event.getLocation());
        new SoundEffect(Sound.ENTITY_FIREWORK_ROCKET_SHOOT, 1.2f, 2.0f).play(event.getLocation());
        final TextColor color = item.getRarity().getColor();
        Particle.FLASH.builder()
                .location(event.getLocation())
                .color(Color.fromRGB(color.red(), color.green(), color.blue()))
                .allPlayers()
                .count(1)
                .speed(0)
                .spawn();
    }

    @EventHandler
    public void onCombatLog(PlayerCombatLogEvent event) {
        for (ItemStack itemStack : event.getPlayer().getInventory().getContents()) {
            if (itemStack == null || itemStack.getType() == Material.AIR) continue;

            itemFactory.fromItemStack(itemStack).ifPresent(item -> {
                if (!item.getRarity().isImportant()) {
                    return;
                }

                event.setSafe(false);
                event.setDuration(System.currentTimeMillis()); // Permanent combat log
            });
        }
    }
}
