package me.mykindos.betterpvp.champions.champions.builds;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.builds.event.ChampionsBuildLoadedEvent;
import me.mykindos.betterpvp.champions.champions.builds.repository.BuildRepository;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlush;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.playerstate.session.PlayerWriteChain;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

@Singleton
@Getter
public class BuildManager extends Manager<String, GamerBuilds> implements PlayerDataFlush {

    private final ClientManager clientManager;
    private final BuildRepository buildRepository;
    private final Champions champions;
    private final ChampionsSkillManager championsSkillManager;
    // The load each player's builds are waiting for. Loads run off the main thread, so a quit can land mid-load.
    private final Map<String, Object> loads = new HashMap<>();
    // Keyed by identity, because a build's equals changes as it is edited. Guarded by itself, since a flush for the
    // next server can come from any thread.
    private final Map<RoleBuild, BukkitTask> saves = new IdentityHashMap<>();
    private final PlayerWriteChain writes = new PlayerWriteChain();

    @Inject
    BuildManager(ClientManager clientManager, BuildRepository buildRepository, Champions champions,
                 ChampionsSkillManager championsSkillManager, PlayerDataFlushes flushes) {
        this.clientManager = clientManager;
        this.buildRepository = buildRepository;
        this.champions = champions;
        this.championsSkillManager = championsSkillManager;
        flushes.register(this);
    }

    public void loadBuilds(Player player) {
        final String key = player.getUniqueId().toString();
        final Object load = new Object();
        synchronized (loads) {
            loads.put(key, load);
        }
        GamerBuilds builds = new GamerBuilds(clientManager.search().online(player));
        getBuildRepository().loadBuilds(builds);
        getBuildRepository().loadDefaultBuilds(builds);
        final List<RoleBuild> activated = builds.activateMissingBuilds();
        synchronized (loads) {
            // A quit, or a newer join, since this load began owns the player's builds now
            if (!loads.remove(key, load)) {
                return;
            }
            addObject(key, builds);
        }
        activated.forEach(this::activate);
        UtilServer.runTask(champions, () -> {
            UtilServer.callEvent(new ChampionsBuildLoadedEvent(player, builds));
        });
    }

    /**
     * gets a random build for the player, for the specific role and build id
     * <p>Does not override current role build.</p>
     * @param player the player
     * @param role the role
     * @param id the id of the build
     * @return the Random RoleBuild
     */
    public RoleBuild getRandomBuild(Player player, Role role, int id) {
        //First, generate a set of valid skills
        List<Skill> eligibleSkills = new java.util.ArrayList<>(championsSkillManager.getSkillsForRole(role).stream().filter(Skill::isEnabled).toList());

        Client client = clientManager.search().online(player);
        //player should already have a valid build
        RoleBuild build = new RoleBuild(client.getId(), player.getUniqueId(), role, id);
        for (int i = build.getPoints(); i > 0; i--) {
            //choose an eligible skill
            Skill skill = eligibleSkills.get(UtilMath.randomInt(0, eligibleSkills.size()));
            if (build.getActiveSkills().contains(skill)) {
                //we have this skill already, need to update it
                BuildSkill buildSkill = build.getBuildSkill(skill.getType());
                buildSkill.setLevel(buildSkill.getLevel() + 1);
                if (buildSkill.getLevel() == buildSkill.getSkill().getMaxLevel()) {
                    //we cannot put more levels in this skill, it is now ineligible
                    eligibleSkills.remove(skill);
                }
            } else {
                //this is a new skill
                build.setSkill(skill.getType(), skill, 1);
                //remove this skill if it is a single level skill
                if (skill.getMaxLevel() == 1) {
                    eligibleSkills.remove(skill);
                }
                //we now need to invalidate all other skills of this type
                eligibleSkills.removeIf(elligibleSkill -> {
                    if (!skill.equals(elligibleSkill)) {
                        return skill.getType() == elligibleSkill.getType();
                    }
                    return false;
                });
            }
            build.takePoint();
        }
        return build;
    }

    /**
     * Generates a random build for the specified role
     * This is a destructive option, it replaces the build for the specified Role/ID
     * @param player the player generating the build
     * @param role the role to generate the build for
     * @param id the id of the build to generate the build for
     */
    public RoleBuild generateRandomBuild(Player player, Role role, int id) {
        RoleBuild newRoleBuild = getRandomBuild(player, role, id);
        this.getObject(player.getUniqueId().toString()).orElseThrow().setBuild(newRoleBuild, role, id);
        save(newRoleBuild);
        return newRoleBuild;
    }

    /** Saves the build now, after the player's earlier build writes. */
    public CompletableFuture<Void> save(RoleBuild build) {
        return writes.then(build.getClientUUID(), () -> getBuildRepository().update(build));
    }

    /** Makes the build its role's active one, after the player's earlier build writes. */
    public CompletableFuture<Void> activate(RoleBuild build) {
        return writes.then(build.getClientUUID(), () -> getBuildRepository().activate(build));
    }

    /**
     * Saves a build a moment after its last change, replacing any save still waiting for it. Leaving the server, a
     * reload and disabling the plugin save it at once. Main thread only.
     */
    public void saveSoon(RoleBuild build) {
        synchronized (saves) {
            final BukkitTask waiting = saves.remove(build);
            if (waiting != null) {
                waiting.cancel();
            }
            saves.put(build, UtilServer.runTaskLater(champions, () -> {
                synchronized (saves) {
                    saves.remove(build);
                }
                save(build);
            }, 40L));
        }
    }

    /**
     * Saves at once every build of the player that is waiting to be saved, and completes once those and every earlier
     * build write of theirs have landed. The next server waits for this before it loads their builds. A save that
     * fails waits again for the next flush.
     */
    @Override
    public @NotNull CompletableFuture<Void> flush(@NotNull UUID player) {
        final CompletableFuture<?>[] started = flushSaves(build -> build.getClientUUID().equals(player)).stream()
                .map(build -> save(build).whenComplete((ignored, failure) -> {
                    if (failure != null) {
                        synchronized (saves) {
                            saves.putIfAbsent(build, null);
                        }
                    }
                }))
                .toArray(CompletableFuture[]::new);
        return writes.settled(player).thenCompose(ignored -> CompletableFuture.allOf(started));
    }

    /** Saves at once every build waiting to be saved. */
    public void flushSaves() {
        flushSaves(build -> true).forEach(this::save);
    }

    /** Takes the waiting saves {@code which} matches, cancelling their timers. */
    private List<RoleBuild> flushSaves(Predicate<RoleBuild> which) {
        final List<RoleBuild> taken = new ArrayList<>();
        synchronized (saves) {
            final Iterator<Map.Entry<RoleBuild, BukkitTask>> pending = saves.entrySet().iterator();
            while (pending.hasNext()) {
                final Map.Entry<RoleBuild, BukkitTask> entry = pending.next();
                final RoleBuild build = entry.getKey();
                final BukkitTask task = entry.getValue();
                if (!which.test(build)) {
                    continue;
                }
                pending.remove();
                if (task != null) {
                    task.cancel();
                }
                taken.add(build);
            }
        }
        return taken;
    }

    /** Forgets the player's builds, and any load of them still reading the database. */
    public void unload(String player) {
        synchronized (loads) {
            loads.remove(player);
            removeObject(player);
        }
    }

    public void reloadBuilds() {
        flushSaves();
        getObjects().clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            loadBuilds(player);
        }
    }


}
