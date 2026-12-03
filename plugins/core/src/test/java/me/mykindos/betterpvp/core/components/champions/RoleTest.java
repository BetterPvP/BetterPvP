package me.mykindos.betterpvp.core.components.champions;

import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A class's armour piece for each slot, its short prefix, and the keys its names and descriptions are read from. */
@DisplayName("A role")
class RoleTest {

    @Test
    @DisplayName("wears its own piece in each armour slot, and has none for a hand")
    void armour() {
        assertEquals(Material.LEATHER_HELMET, Role.ASSASSIN.getMaterial(EquipmentSlot.HEAD));
        assertEquals(Material.IRON_CHESTPLATE, Role.KNIGHT.getMaterial(EquipmentSlot.CHEST));
        assertEquals(Material.DIAMOND_LEGGINGS, Role.BRUTE.getMaterial(EquipmentSlot.LEGS));
        assertEquals(Material.NETHERITE_BOOTS, Role.WARLOCK.getMaterial(EquipmentSlot.FEET));
        assertThrows(IllegalArgumentException.class, () -> Role.MAGE.getMaterial(EquipmentSlot.HAND));
    }

    @Test
    @DisplayName("is named by its stable name, prefixed by its first letter, and the default is the knight")
    void names() {
        assertEquals("Ranger", Role.RANGER.getName());
        assertEquals("R", Role.RANGER.getPrefix());
        assertSame(Role.KNIGHT, Role.DEFAULT);
    }

    @Test
    @DisplayName("reads its display name, description and summary from its own keys")
    void translations() {
        assertEquals("core.role.mage.name", ((TranslatableComponent) Role.MAGE.getDisplayName()).key());
        assertEquals("core.role.mage.description", ((TranslatableComponent) Role.MAGE.getDescriptionComponent()).key());
        assertEquals("core.role.mage.summary", ((TranslatableComponent) Role.MAGE.getSummaryComponent()).key());
    }
}
