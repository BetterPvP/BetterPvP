package me.mykindos.betterpvp.core.framework.economy;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** An item is a coin only when it carries a coin amount, and the drop settings default to a tenth on every death. */
class CoinItemTest {

    @Test
    void anItemWithoutMetaIsNotACoin() {
        final ItemStack plain = mock(ItemStack.class);

        assertEquals(OptionalInt.empty(), CoinItem.getCoinAmount(plain));
    }

    @Test
    void anItemWithoutACoinAmountIsNotACoin() {
        assertEquals(OptionalInt.empty(), CoinItem.getCoinAmount(itemWith(null)));
    }

    @Test
    void aCoinCarriesItsAmount() {
        assertEquals(OptionalInt.of(250), CoinItem.getCoinAmount(itemWith(250)));
    }

    @Test
    void dropSettingsAreReadWithTheirDefaults() {
        final ExtendedYamlConfiguration config = mock(ExtendedYamlConfiguration.class);
        when(config.getOrSaveBoolean("clans.coins.dropCoinsOnDeath", true)).thenReturn(false);
        when(config.getOrSaveObject("clans.coins.percentCoinsDroppedOnDeath", 0.10, Double.class)).thenReturn(0.25);

        final CoinDropConfig settings = CoinDropConfig.read(config);

        assertFalse(settings.isDropCoinsOnDeath());
        assertEquals(0.25, settings.getPercentCoinsDroppedOnDeath());
    }

    private static ItemStack itemWith(Integer coins) {
        final ItemStack stack = mock(ItemStack.class);
        final ItemMeta meta = mock(ItemMeta.class);
        final PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(stack.hasItemMeta()).thenReturn(true);
        when(stack.getItemMeta()).thenReturn(meta);
        when(meta.getPersistentDataContainer()).thenReturn(data);
        when(data.has(CoreNamespaceKeys.COIN_AMOUNT, PersistentDataType.INTEGER)).thenReturn(coins != null);
        when(data.get(CoreNamespaceKeys.COIN_AMOUNT, PersistentDataType.INTEGER)).thenReturn(coins);
        return stack;
    }

}
