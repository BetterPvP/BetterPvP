package me.mykindos.betterpvp.clans.world.camp;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;
import lombok.AccessLevel;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Setter;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.recruit.SettlerCandidate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A camp as it is kept between visits: everything about it that its world does not hold by itself.
 * <p>
 * The world is built from a template and can be rebuilt from one at any time, so nothing that has to survive that
 * lives in its blocks. What does live here is what the clan chose and what it has raised.
 */
@Data
@NoArgsConstructor
public class Camp {

    /** Which template the world is built from, or null while the clan has not chosen and takes the default. */
    private @Nullable String skin;

    /** The structures the clan has raised or is raising. */
    private Holding holding = new Holding();

    /** The settlers living in the camp. */
    private Roster roster = new Roster();

    /** Candidates waiting at the Dock, from boats and milestones. */
    private List<SettlerCandidate> arrivals = new ArrayList<>();

    /** When the next boat comes in, or 0 before the first is due. */
    private long nextArrivalAt;

    /** Candidates on the Steward's hiring board. */
    private List<SettlerCandidate> hiringBoard = new ArrayList<>();

    /** When the hiring board was last rolled, or 0 before it ever was. */
    private long boardRolledAt;

    /** The clan levels whose settlers have been sent. */
    private Set<Integer> milestones = new HashSet<>();

    /** Whether the camp has been given the settlers every camp starts with. */
    private boolean startingSettlers;

    /** Resource balance, by resource id. */
    private Map<String, Integer> resources = new LinkedHashMap<>();

    /** What each rank may do, or null for the configured defaults. */
    private @Nullable Map<ClanMember.MemberRank, Set<ConstructionAction>> permissions;

    /** What members of allied clans may do, or null for the configured defaults. */
    private @Nullable Set<ConstructionAction> allyActions;

    /** Whether members of allied clans may open containers, or null for the configured default. */
    private @Nullable Boolean allyContainers;

    /** What each rank may do to the camp's settlers, or null for the configured defaults. */
    private @Nullable Map<ClanMember.MemberRank, Set<SettlerAction>> settlerPermissions;

    /** Items saved in a Storehouse's lockbox, by structure, until {@link #returnLockboxItems()} moves them out. */
    private Map<UUID, List<String>> lockboxes = new HashMap<>();

    /** What its record holds that nothing reads, such as what structure upgrades kept, written back as it was. */
    @Setter(AccessLevel.NONE)
    private Map<String, Object> unread = new LinkedHashMap<>();

    @JsonAnyGetter
    public Map<String, Object> getUnread() {
        return unread;
    }

    @JsonAnySetter
    void keepUnread(String name, @Nullable Object value) {
        unread.put(name, value);
    }

    /**
     * Moves what each lockbox holds into the storage of its Storehouse. No container has that key, so the items go into
     * the Storehouse's chests when it is shown, and what does not fit drops there.
     */
    void returnLockboxItems() {
        for (PlacedStructure structure : holding.getStructures()) {
            final List<String> items = lockboxes.remove(structure.getId());
            if (items != null) {
                final Map<String, List<String>> storage = structure.getStorage() == null
                        ? new HashMap<>() : new HashMap<>(structure.getStorage());
                storage.put("lockbox", items);
                structure.setStorage(storage);
            }
        }
    }

    public int getResource(String resource) {
        return resources.getOrDefault(resource, 0);
    }

    /** The permissions this camp has set, copying them from {@code defaults} the first time any are changed. */
    public Map<ClanMember.MemberRank, Set<ConstructionAction>> ownPermissions(
            Map<ClanMember.MemberRank, Set<ConstructionAction>> defaults) {
        if (permissions == null) {
            permissions = new EnumMap<>(ClanMember.MemberRank.class);
            defaults.forEach((rank, actions) -> {
                final Set<ConstructionAction> copy = EnumSet.noneOf(ConstructionAction.class);
                copy.addAll(actions);
                permissions.put(rank, copy);
            });
        }
        return permissions;
    }

    /** The settler permissions this camp has set, copying them from {@code defaults} the first time any change. */
    public Map<ClanMember.MemberRank, Set<SettlerAction>> ownSettlerPermissions(
            Map<ClanMember.MemberRank, Set<SettlerAction>> defaults) {
        if (settlerPermissions == null) {
            settlerPermissions = new EnumMap<>(ClanMember.MemberRank.class);
            defaults.forEach((rank, actions) -> {
                final Set<SettlerAction> copy = EnumSet.noneOf(SettlerAction.class);
                copy.addAll(actions);
                settlerPermissions.put(rank, copy);
            });
        }
        return settlerPermissions;
    }

    /** Reads saved construction permissions, leaving out any action that does not exist. */
    @JsonSetter("permissions")
    private void readPermissions(@Nullable Map<ClanMember.MemberRank, Set<String>> saved) {
        if (saved == null) {
            return;
        }
        permissions = new EnumMap<>(ClanMember.MemberRank.class);
        saved.forEach((rank, names) -> permissions.put(rank, constructionActions(names)));
    }

    /** Reads what allies may do, leaving out any action that does not exist. */
    @JsonSetter("allyActions")
    private void readAllyActions(@Nullable Set<String> saved) {
        allyActions = saved == null ? null : constructionActions(saved);
    }

    private static Set<ConstructionAction> constructionActions(Set<String> names) {
        return names.stream()
                .map(ConstructionAction::saved)
                .flatMap(Optional::stream)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(ConstructionAction.class)));
    }

    /** Reads saved settler permissions, leaving out any action that does not exist. */
    @JsonSetter("settlerPermissions")
    private void readSettlerPermissions(@Nullable Map<ClanMember.MemberRank, Set<String>> saved) {
        if (saved == null) {
            return;
        }
        settlerPermissions = new EnumMap<>(ClanMember.MemberRank.class);
        saved.forEach((rank, names) -> settlerPermissions.put(rank, Arrays.stream(SettlerAction.values())
                .filter(action -> names.contains(action.name()))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(SettlerAction.class)))));
    }

    /** The actions this camp lets allies take, copying them from {@code defaults} the first time they are changed. */
    public Set<ConstructionAction> ownAllyActions(Set<ConstructionAction> defaults) {
        if (allyActions == null) {
            allyActions = EnumSet.noneOf(ConstructionAction.class);
            allyActions.addAll(defaults);
        }
        return allyActions;
    }
}
