package me.mykindos.betterpvp.champions.champions.skills.tags;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which skills something applies to, by tag, {@link SkillType} and {@link Role}. An augment uses one to say which
 * skills it can modify. An empty set puts no limit on its part, so {@link #ANY} matches every skill.
 *
 * @param allOf  tags a skill must all have
 * @param noneOf tags a skill must not have
 * @param types  slots a skill must be in, any of them; empty for any slot
 * @param roles  roles a skill must belong to, any of them; empty for any role. A global skill has no role, so it
 *               never matches a role limit
 */
public record SkillSelector(Set<SkillTag> allOf, Set<SkillTag> noneOf, Set<SkillType> types, Set<Role> roles)
        implements Predicate<Skill> {

    public static final SkillSelector ANY = new SkillSelector(Set.of(), Set.of(), Set.of(), Set.of());

    public SkillSelector {
        allOf = Set.copyOf(allOf);
        noneOf = Set.copyOf(noneOf);
        types = Set.copyOf(types);
        roles = Set.copyOf(roles);
    }

    /**
     * @return a selector for skills that have every one of these tags
     */
    public static SkillSelector tagged(SkillTag... tags) {
        return ANY.withTags(tags);
    }

    public SkillSelector withTags(SkillTag... tags) {
        return new SkillSelector(union(allOf, tags), noneOf, types, roles);
    }

    public SkillSelector withoutTags(SkillTag... tags) {
        return new SkillSelector(allOf, union(noneOf, tags), types, roles);
    }

    public SkillSelector ofTypes(SkillType... skillTypes) {
        return new SkillSelector(allOf, noneOf, Set.of(skillTypes), roles);
    }

    public SkillSelector ofRoles(Role... skillRoles) {
        return new SkillSelector(allOf, noneOf, types, Set.of(skillRoles));
    }

    @Override
    public boolean test(Skill skill) {
        final Set<SkillTag> tags = skill.getSkillTags();
        if (!tags.containsAll(allOf)) {
            return false;
        }
        for (SkillTag tag : noneOf) {
            if (tags.contains(tag)) {
                return false;
            }
        }
        if (!types.isEmpty() && !types.contains(skill.getType())) {
            return false;
        }
        final Role role = skill.getClassType();
        return roles.isEmpty() || (role != null && roles.contains(role));
    }

    private static Set<SkillTag> union(Set<SkillTag> base, SkillTag[] more) {
        final EnumSet<SkillTag> result = EnumSet.noneOf(SkillTag.class);
        result.addAll(base);
        result.addAll(List.of(more));
        return result;
    }
}
