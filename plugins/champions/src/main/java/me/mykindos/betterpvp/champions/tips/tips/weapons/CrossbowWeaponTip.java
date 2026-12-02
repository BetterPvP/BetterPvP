package me.mykindos.betterpvp.champions.tips.tips.weapons;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.combat.ChampionsCombatConfig;
import me.mykindos.betterpvp.champions.tips.ChampionsTip;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
public class CrossbowWeaponTip extends ChampionsTip {

    private final TypedConfig<ChampionsCombatConfig> combatConfig;

    @Inject
    CrossbowWeaponTip(Champions champions, TypedConfig<ChampionsCombatConfig> combatConfig) {
        this.combatConfig = combatConfig;
        super(champions, 1, 1);
        setComponent(generateComponent());
    }

    @Override
    public Component generateComponent() {
        Component component = Translations.component("champions.tip.crossbowweapontip",
                Component.text("boost", NamedTextColor.GOLD),
                Component.text("1", NamedTextColor.YELLOW));
        if (combatConfig.get().isCrossbowCooldownEnabled()) {
            component = component.appendSpace().append(Translations.component("champions.tip.crossbowweapontip.cooldown",
                    Component.text(String.valueOf(combatConfig.get().getCrossbowCooldownSeconds()), NamedTextColor.YELLOW)));
        }

        return component;
    }

    @Override
    public String getName() {
        return "crossbowweapontip";
    }

    @Override
    public boolean isValid(Player player, Role role) {
        return !combatConfig.get().isCrossbowsDisabled();
    }
}
