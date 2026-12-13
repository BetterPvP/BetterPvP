package me.mykindos.betterpvp.core.utilities.model.item.banner;

import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Every dye colour has a banner colour of the same name, and each banner reads back as its colour. */
class BannerColorTest {

    @ParameterizedTest
    @EnumSource(DyeColor.class)
    void everyDyeHasTheBannerOfItsName(DyeColor dye) {
        final BannerColor color = BannerColor.fromDye(dye);

        assertEquals(dye.name(), color.name());
        assertEquals(color, BannerColor.fromType(Material.valueOf(dye.name() + "_BANNER")));
    }

    @Test
    void somethingThatIsNotABannerHasNoColour() {
        assertThrows(IllegalArgumentException.class, () -> BannerColor.fromType(Material.WHITE_WOOL));
    }
}
