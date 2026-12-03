package me.mykindos.betterpvp.core.item.component.impl.socketables;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.stat.ItemStat;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Constructor;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Runes and gems describe themselves and fit only the items their groups allow")
class SocketableDefinitionsTest {

    @ParameterizedTest(name = "{0}")
    @DisplayName("each one has a name, its own key, a description with its numbers filled in and at least one group")
    @ValueSource(strings = {
            "gems.diamond.DiamondGem", "gems.emerald.EmeraldGem", "gems.ruby.RubyGem", "gems.sapphire.SapphireGem",
            "runes.attraction.AttractionRune", "runes.brutality.BrutalityRune", "runes.detonation.DetonationRune",
            "runes.essence.EssenceRune", "runes.ferocity.FerocityRune", "runes.flameguard.FlameguardRune",
            "runes.forestwright.ForestwrightRune", "runes.greed.GreedRune", "runes.hookmaster.HookmasterRune",
            "runes.momentum.MomentumRune", "runes.moonseer.MoonseerRune", "runes.recovery.RecoveryRune",
            "runes.scorching.ScorchingRune", "runes.slayer.SlayerRune", "runes.stonecaller.StonecallerRune",
            "runes.unbreaking.UnbreakingRune", "runes.vampirism.VampirismRune", "runes.wanderer.WandererRune",
    })
    void eachDescribesItself(String type) throws ReflectiveOperationException {
        final Class<?> socketableClass = Class.forName("me.mykindos.betterpvp.core.item.component.impl.socketables." + type);
        final Socketable socketable = build(socketableClass);

        assertEquals(socketableClass.getField("KEY").get(null), socketable.getKey());
        assertFalse(socketable.getName().isBlank());
        assertFalse(socketable.getDescription().matches(".*%[sdf].*"), socketable.getDescription());
        assertNotNull(socketable.getDescriptionLines());
        assertNotNull(socketable.getDisplayName());
        assertFalse(socketable.getGroups().isEmpty());
        for (ItemStat<?> stat : socketable.getStats()) {
            final ItemStat<Object> typed = cast(stat);
            assertTrue(typed.getType().isValidValue(typed.getValue()), socketable.getName());
        }
        assertEquals(socketable.getDescription(), build(socketableClass).getDescription());
    }

    @Test
    @DisplayName("armour pieces, weapons and tools are told apart by their group and material")
    void groupsTellItemsApart() {
        final BaseItem helmet = item(ItemGroup.ARMOR, Material.IRON_HELMET);
        final BaseItem boots = item(ItemGroup.ARMOR, Material.DIAMOND_BOOTS);
        final BaseItem pickaxe = item(ItemGroup.TOOL, Material.IRON_PICKAXE);

        assertTrue(SocketableGroups.ALL.canApply(pickaxe));
        assertTrue(SocketableGroups.ARMOR.canApply(helmet));
        assertFalse(SocketableGroups.ARMOR.canApply(pickaxe));
        assertTrue(SocketableGroups.HELMET.canApply(helmet));
        assertFalse(SocketableGroups.HELMET.canApply(boots));
        assertTrue(SocketableGroups.BOOTS.canApply(boots));
        assertTrue(SocketableGroups.CHESTPLATE.canApply(item(ItemGroup.ARMOR, Material.IRON_CHESTPLATE)));
        assertTrue(SocketableGroups.LEGGINGS.canApply(item(ItemGroup.ARMOR, Material.IRON_LEGGINGS)));
        assertTrue(SocketableGroups.TOOL.canApply(pickaxe));
        assertTrue(SocketableGroups.PICKAXE.canApply(pickaxe));
        assertFalse(SocketableGroups.AXE.canApply(pickaxe));
        assertTrue(SocketableGroups.AXE.canApply(item(ItemGroup.TOOL, Material.IRON_AXE)));
        assertTrue(SocketableGroups.HOE.canApply(item(ItemGroup.TOOL, Material.IRON_HOE)));
        assertTrue(SocketableGroups.SHOVEL.canApply(item(ItemGroup.TOOL, Material.IRON_SHOVEL)));
        assertTrue(SocketableGroups.FISHING_ROD.canApply(item(ItemGroup.TOOL, Material.FISHING_ROD)));
        assertTrue(SocketableGroups.BOW.canApply(item(ItemGroup.WEAPON, Material.CROSSBOW)));
    }

    @Test
    @DisplayName("melee and ranged runes need a weapon of that kind, whether given the base item or an instance")
    void weaponGroupsNeedTheRightKindOfWeapon() {
        final WeaponItem sword = weapon(List.of(WeaponItem.Group.MELEE));
        final WeaponItem bow = weapon(List.of(WeaponItem.Group.RANGED));
        final ItemInstance swordInstance = mock(ItemInstance.class);
        when(swordInstance.getItemGroup()).thenReturn(ItemGroup.WEAPON);
        when(swordInstance.getBaseItem()).thenReturn(sword);

        assertTrue(SocketableGroups.MELEE_WEAPON.canApply(sword));
        assertTrue(SocketableGroups.MELEE_WEAPON.canApply(swordInstance));
        assertFalse(SocketableGroups.MELEE_WEAPON.canApply(bow));
        assertTrue(SocketableGroups.RANGED_WEAPON.canApply(bow));
        assertFalse(SocketableGroups.RANGED_WEAPON.canApply(sword));
        assertFalse(SocketableGroups.MELEE_WEAPON.canApply(item(ItemGroup.ARMOR, Material.IRON_SWORD)));
        assertFalse(SocketableGroups.MELEE_WEAPON.canApply(item(ItemGroup.WEAPON, Material.IRON_SWORD)));
        assertNotNull(SocketableGroups.MELEE_WEAPON.getDisplayComponent());
    }

    @SuppressWarnings("unchecked")
    private static Socketable build(Class<?> type) throws ReflectiveOperationException {
        final Constructor<?> constructor = type.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        final Object[] arguments = new Object[constructor.getParameterCount()];
        for (int i = 0; i < arguments.length; i++) {
            arguments[i] = constructor.getParameterTypes()[i] == Provider.class
                    ? (Provider<Object>) () -> null : mock(constructor.getParameterTypes()[i]);
        }
        return (Socketable) constructor.newInstance(arguments);
    }

    @SuppressWarnings("unchecked")
    private static ItemStat<Object> cast(ItemStat<?> stat) {
        return (ItemStat<Object>) stat;
    }

    private static BaseItem item(ItemGroup group, Material material) {
        final ItemStack model = mock(ItemStack.class);
        when(model.getType()).thenReturn(material);
        final BaseItem item = mock(BaseItem.class);
        when(item.getItemGroup()).thenReturn(group);
        when(item.getModel()).thenReturn(model);
        return item;
    }

    private static WeaponItem weapon(List<WeaponItem.Group> groups) {
        final WeaponItem weapon = mock(WeaponItem.class);
        when(weapon.getItemGroup()).thenReturn(ItemGroup.WEAPON);
        when(weapon.getGroups()).thenReturn(groups);
        return weapon;
    }
}
