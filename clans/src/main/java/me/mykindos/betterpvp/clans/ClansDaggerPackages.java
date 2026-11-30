package me.mykindos.betterpvp.clans;

import java.util.List;

/**
 * The Clans packages whose classes Dagger builds. Guice's classpath scans skip them, so nothing in them is built
 * twice.
 */
public final class ClansDaggerPackages {

    private static final List<String> PACKAGES = List.of(
            "me.mykindos.betterpvp.clans.auctionhouse",
            "me.mykindos.betterpvp.clans.clans.commands",
            "me.mykindos.betterpvp.clans.clans.core.mailbox",
            "me.mykindos.betterpvp.clans.clans.explosion",
            "me.mykindos.betterpvp.clans.clans.fatigue",
            "me.mykindos.betterpvp.clans.clans.insurance",
            "me.mykindos.betterpvp.clans.clans.leaderboard",
            "me.mykindos.betterpvp.clans.clans.listeners",
            "me.mykindos.betterpvp.clans.clans.map",
            "me.mykindos.betterpvp.clans.clans.pillage",
            "me.mykindos.betterpvp.clans.clans.protection",
            "me.mykindos.betterpvp.clans.clans.transport",
            "me.mykindos.betterpvp.clans.clans.writer",
            "me.mykindos.betterpvp.clans.clans.zone",
            "me.mykindos.betterpvp.clans.combat",
            "me.mykindos.betterpvp.clans.display",
            "me.mykindos.betterpvp.clans.item",
            "me.mykindos.betterpvp.clans.quest",
            "me.mykindos.betterpvp.clans.settings",
            "me.mykindos.betterpvp.clans.tips",
            "me.mykindos.betterpvp.clans.world.aldenmark",
            "me.mykindos.betterpvp.clans.world.camp",
            "me.mykindos.betterpvp.clans.world.generic",
            "me.mykindos.betterpvp.clans.world.mine",
            "me.mykindos.betterpvp.clans.world.props",
            "me.mykindos.betterpvp.clans.world.residents",
            "me.mykindos.betterpvp.clans.world.resource",
            "me.mykindos.betterpvp.clans.world.sailing",
            "me.mykindos.betterpvp.clans.world.ship",
            "me.mykindos.betterpvp.clans.world.spawn",
            "me.mykindos.betterpvp.clans.world.terrain",
            "me.mykindos.betterpvp.clans.world.whatsnew");

    private ClansDaggerPackages() {
    }

    public static List<String> packages() {
        return PACKAGES;
    }

    public static boolean owns(Class<?> type) {
        final String name = type.getPackageName();
        for (String moved : PACKAGES) {
            if (name.equals(moved) || name.startsWith(moved + ".")) {
                return true;
            }
        }
        return false;
    }

}
