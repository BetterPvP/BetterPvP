package me.mykindos.betterpvp.champions.champions.builds;

import lombok.Data;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.components.champions.Role;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

@Data
public class GamerBuilds {

    private final Client client;
    private final List<RoleBuild> builds = new ArrayList<>();
    private final HashMap<String, RoleBuild> activeBuilds = new HashMap<>();

    /**
     * The role's active build, or its lowest numbered build when none is marked active.
     *
     * @return null only when the player has no build for the role
     */
    @Nullable
    public RoleBuild getActiveBuild(Role role) {
        final RoleBuild active = activeBuilds.get(role.getName());
        return active != null ? active : firstBuild(role);
    }

    /**
     * Marks the lowest numbered build active for every role that has builds but no active one.
     *
     * @return the builds that became active, which still need saving as active
     */
    public List<RoleBuild> activateMissingBuilds() {
        final List<RoleBuild> activated = new ArrayList<>();
        for (Role role : Role.values()) {
            final RoleBuild first = activeBuilds.containsKey(role.getName()) ? null : firstBuild(role);
            if (first != null) {
                first.setActive(true);
                activeBuilds.put(role.getName(), first);
                activated.add(first);
            }
        }
        return activated;
    }

    @Nullable
    private RoleBuild firstBuild(Role role) {
        return builds.stream()
                .filter(build -> build.getRole() == role)
                .min(Comparator.comparingInt(RoleBuild::getId))
                .orElse(null);
    }

    public Optional<RoleBuild> getBuild(Role role, int id){
        return builds.stream().filter(build -> build.getRole() == role && build.getId() == id).findFirst();
    }

    public void setBuild(RoleBuild newRoleBuild, Role role, int id) {
        builds.replaceAll(roleBuild -> {
            if (roleBuild.getRole() == role && roleBuild.getId() == id){
                // A replaced active build hands its place to the new one
                if (roleBuild.isActive()) {
                    newRoleBuild.setActive(true);
                    activeBuilds.put(role.getName(), newRoleBuild);
                }
                return newRoleBuild;
            }
            return roleBuild;
        });
    }
}
