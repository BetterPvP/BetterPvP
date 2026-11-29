package me.mykindos.betterpvp.champions.champions.npc;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.screen.SkillScreens;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import me.mykindos.betterpvp.core.utilities.events.GetEntityRelationshipEvent;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.WeakHashMap;

@BPvPListener
@Singleton
public class KitSelectorListener implements Listener {

    protected final WeakHashMap<Entity, KitSelector> selectors = new WeakHashMap<>();
    private final RoleManager roleManager;
    private final ItemFactory itemFactory;
    private final SkillScreens skillScreens;

    @Inject
    KitSelectorListener(RoleManager roleManager, ItemFactory itemFactory, SkillScreens skillScreens) {
        this.roleManager = roleManager;
        this.itemFactory = itemFactory;
        this.skillScreens = skillScreens;
    }

    @EventHandler
    public void onDamage(DamageEvent event) {
        if (selectors.containsKey(event.getDamagee())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!selectors.containsKey(event.getRightClicked()) || event.getPlayer().getGameMode() == GameMode.SPECTATOR) {
            return;
        }

        event.setCancelled(true);

        // Equip
        final KitSelector selector = selectors.get(event.getRightClicked());
        final Role role = selector.getRole();
        final Player player = event.getPlayer();

        final KitSelectorUseEvent useEvent = new KitSelectorUseEvent(event.getPlayer(), selector);
        useEvent.callEvent();
        if (useEvent.isCancelled()) {
            return;
        }

        roleManager.equipRole(player, role, RoleChangeCause.KIT_SELECTOR);
        if (selector.isEquip()) {
            // Equip them
            roleManager.equipWeapons(player);
            new SoundEffect(Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f).play(player);
        }

        if (selector.isEditor()) {
            skillScreens.openClass(player, role, selector.getBuildExtra());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRelation(GetEntityRelationshipEvent event) {
        if (!selectors.containsKey(event.getTarget())) {
            return;
        }

        event.setEntityProperty(EntityProperty.ALL);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTarget(EntityCanHurtEntityEvent event) {
        if (!selectors.containsKey(event.getDamagee())) {
            return;
        }

        event.setResult(Event.Result.DENY);
    }

    // Remove dead players from nearby entity fetches, like AoE skills
    @EventHandler(priority = EventPriority.LOWEST)
    public void onFetchNearby(FetchNearbyEntityEvent<?> event) {
        event.getEntities().removeIf(pair -> selectors.containsKey(pair.get()));
    }
}
