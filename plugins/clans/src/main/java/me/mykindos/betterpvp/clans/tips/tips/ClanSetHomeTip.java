package me.mykindos.betterpvp.clans.tips.tips;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.tips.ClanTip;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.tips.types.IRunCommand;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
public class ClanSetHomeTip extends ClanTip implements IRunCommand {

    @Inject
    ClanSetHomeTip(Clans clans) {
        super(clans, 2, 1);
        setComponent(generateComponent());
    }

    @Override
    public String getName() {
        return "clansethome";
    }

    @Override
    public Component generateComponent() {
        Component runComponent = runCommand("/c sethome");
        return Translations.component("clans.tip.sethome", runComponent).colorIfAbsent(NamedTextColor.GRAY);
    }

    @Override
    public  boolean isValid(Player player, Clan clan) {
        return clan != null && clan.getAdminsAsPlayers().contains(player);
    }
}
