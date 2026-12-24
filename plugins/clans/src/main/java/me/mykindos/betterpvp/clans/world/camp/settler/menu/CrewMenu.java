package me.mykindos.betterpvp.clans.world.camp.settler.menu;

import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.model.item.ClickActions;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureType;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.SettlerSite;
import me.mykindos.betterpvp.core.world.settler.crew.CrewRule;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * One job's crew: how many Workers it needs and has, how fast it runs, who is on it, and the free Workers
 * who could join. Workers stay on a crew until its job ends.
 */
class CrewMenu extends AbstractGui implements Windowed {

    private static final int FIRST_FREE_SLOT = 27;
    private static final int FREE_SLOTS = 18;

    private final SiteKey key;
    private final PlacedStructure structure;
    private final Job job;
    private final SettlerSite site;

    /** @param previous where the job list this menu goes back to leads back to */
    CrewMenu(@NotNull CrewMenus menus, @NotNull Player viewer, @NotNull Worksite worksite,
             @NotNull PlacedStructure structure, @Nullable Windowed previous) {
        super(9, 6);
        this.key = worksite.getKey();
        this.structure = structure;
        this.job = structure.getJob();
        this.site = menus.getSettlers().site(key).orElseThrow();

        setItem(4, new SimpleItem(summary(menus, worksite, structure, Material.CLOCK).build()));

        setItem(9, label("clans.settler.crew.members"));
        final List<Settler> crew = menus.getRule().crew(key, job);
        for (int i = 0; i < crew.size() && i < 7; i++) {
            setItem(11 + i, new SimpleItem(worker(crew.get(i)).build()));
        }

        setItem(18, label("clans.settler.crew.free"));
        final boolean allowed = site.allows(viewer, key, SettlerAction.ASSIGN);
        final List<Settler> free = menus.getSettlers().roster(key).map(Roster::getSettlers).orElse(List.of()).stream()
                .filter(menus.getCrews()::isFree)
                .toList();
        if (free.isEmpty()) {
            setItem(FIRST_FREE_SLOT + 4, new SimpleItem(ItemView.builder()
                    .material(Material.BARRIER)
                    .displayName(Translations.component("clans.settler.crew.none_free").color(NamedTextColor.GRAY))
                    .build()));
        }
        for (int i = 0; i < free.size() && i < FREE_SLOTS; i++) {
            final Settler candidate = free.get(i);
            final ItemView.ItemViewBuilder view = worker(candidate);
            if (allowed) {
                view.action(ClickActions.ALL, Translations.component("clans.settler.crew.add"));
            } else {
                view.lore(Translations.component("clans.settler.card.not_allowed").color(NamedTextColor.RED));
            }
            setItem(FIRST_FREE_SLOT + i, new SimpleItem(view.build(), click -> {
                if (allowed) {
                    menus.join(click.getPlayer(), structure.getId(), candidate.getId(), previous);
                }
            }));
        }

        setItem(45, new SimpleItem(ItemView.builder()
                .material(Material.ARROW)
                .displayName(Translations.component("clans.settler.crew.back").color(NamedTextColor.YELLOW))
                .action(ClickActions.ALL, Translations.component("clans.settler.crew.back"))
                .build(), click -> menus.openJobs(click.getPlayer(), previous)));
        setBackground(Menu.BACKGROUND_ITEM);
    }

    /** A job at a glance: what it is, the Workers it still needs before it starts, and its pace. */
    static @NotNull ItemView.ItemViewBuilder summary(@NotNull CrewMenus menus,
                                                     @NotNull Worksite worksite,
                                                     @NotNull PlacedStructure structure, @NotNull Material icon) {
        final Job job = structure.getJob();
        final SiteKey key = worksite.getKey();
        final long now = menus.getTracker().now();
        final int minimum = menus.getRule().minimum(structure, job);
        final int workers = menus.getRule().crew(key, job).size();
        final double speed = job.hasStarted(now) ? job.getRate() : menus.getRule().rate(key, structure, job);
        final Component name = menus.getCatalogue().find(structure.getType())
                .map(StructureType::getDisplayName)
                .orElse(Component.text(structure.getType()));

        final ItemView.ItemViewBuilder view = ItemView.builder()
                .material(icon)
                .hideAdditionalTooltip(true)
                .displayName(name.color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD))
                .lore(CrewJobsMenu.jobName(job).color(NamedTextColor.GRAY));
        if (!job.hasStarted(now)) {
            view.lore(Translations.component("clans.settler.crew.workers", Component.text(workers, NamedTextColor.WHITE),
                    Component.text(minimum, NamedTextColor.WHITE)).color(workers >= minimum ? NamedTextColor.GREEN : NamedTextColor.RED));
        }
        view.lore(Translations.component("clans.settler.crew.speed", Component.text(format(speed), NamedTextColor.WHITE))
                .color(NamedTextColor.GRAY));
        if (job.getHolds().contains(CrewRule.ID)) {
            view.lore(Translations.component("clans.settler.crew.waiting",
                    Component.text(Math.max(0, minimum - workers))).color(NamedTextColor.RED));
        } else if (job.isHeld()) {
            view.lore(Translations.component("clans.camp.upgrade.job_board.paused").color(NamedTextColor.RED));
        } else {
            view.lore(Translations.component("clans.settler.crew.done_in",
                    Component.text(UtilTime.humanReadableFormat(Duration.ofMillis(job.remainingMillis(now)))))
                    .color(NamedTextColor.GRAY));
        }
        return view;
    }

    /** A Worker and what it adds to the job's speed. */
    private @NotNull ItemView.ItemViewBuilder worker(@NotNull Settler settler) {
        return ItemView.builder()
                .material(Material.PLAYER_HEAD)
                .displayName(Component.text(settler.getName(), settler.getRarity().getColor()))
                .lore(SettlerTags.rarity(settler.getRarity()))
                .lore(Translations.component("clans.settler.crew.strength", Component.text(
                        format(site.crewNumbers(key).strength(settler.getRarity())))).color(NamedTextColor.GRAY));
    }

    private static @NotNull SimpleItem label(@NotNull String key) {
        return new SimpleItem(ItemView.builder()
                .material(Material.NAME_TAG)
                .displayName(Translations.component(key).color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD))
                .build());
    }

    private static @NotNull String format(double speed) {
        return String.format(Locale.ROOT, "%.2f", speed);
    }

    @Override
    public @NotNull Component getTitle() {
        return Translations.component("clans.settler.crew.title");
    }
}
