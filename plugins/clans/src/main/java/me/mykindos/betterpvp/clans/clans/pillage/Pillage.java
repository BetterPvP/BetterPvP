package me.mykindos.betterpvp.clans.clans.pillage;

import lombok.Data;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Random;

@Data
public class Pillage {

    private final IClan pillager;
    private final IClan pillaged;
    private final BossBar siegedBar;
    private final BossBar siegingBar;
    private long pillageFinishTime;
    private long absolutionFinishTime;
    private long pillageStartTime;

    public Pillage(IClan pillager, IClan pillaged) {
        this.pillager = pillager;
        this.pillaged = pillaged;

        final BossBar.Color color = BossBar.Color.values()[new Random().nextInt(BossBar.Color.values().length)];
        this.siegedBar = BossBar.bossBar(Component.empty(),
                1.0f,
                color,
        BossBar.Overlay.NOTCHED_20);

        this.siegingBar = BossBar.bossBar(Component.empty(),
                1.0f,
                color,
                BossBar.Overlay.NOTCHED_20);
    }

    public void updateBossBar() {
        final long remainingMillis = pillageFinishTime - System.currentTimeMillis();
        if (remainingMillis <= 0) {
            return;
        }

        final float progress = (float) remainingMillis / (absolutionFinishTime - pillageStartTime);
        if (progress >= 0 && progress <= 1) {
            siegedBar.progress(progress);
            siegingBar.progress(progress);
        }

        final Component time = Translations.component("clans.pillage.bar.time",
                Component.text(remainingMillis / 60_000 % 60), Component.text(remainingMillis / 1000 % 60))
                .color(NamedTextColor.YELLOW);
        siegedBar.name(Translations.component("clans.pillage.bar.sieged",
                Component.text(pillager.getName(), NamedTextColor.RED), time).color(NamedTextColor.GRAY));
        siegingBar.name(Translations.component("clans.pillage.bar.sieging",
                Component.text(pillaged.getName(), NamedTextColor.GREEN), time).color(NamedTextColor.GRAY));
    }
}
