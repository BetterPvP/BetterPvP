package me.mykindos.betterpvp.champions.champions.skills.tags;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which skills something applies to, by tag, by how the skill is used, by {@link SkillType} and by {@link Role}.
 * An augment uses one to say which skills it can modify. An empty set puts no limit on its part, so {@link #ANY}
 * matches every skill.
 * <p>
 * How a skill is used is its skill type, such as {@code CooldownSkill}, {@code ToggledSkill} or {@code ChannelledSkill},
 * so those are matched by class rather than by tag. For example, Echo wants cooldown skills that are not toggles,
 * channels or movement:
 * <pre>{@code
 * SkillSelector.ANY.implementing(CooldownSkill.class)
 *         .notImplementing(ToggledSkill.class, ChannelledSkill.class)
 *         .withoutTags(SkillTag.MOVEMENT)
 * }</pre>
 *
 * @param allOf           tags a skill must all have
 * @param noneOf          tags a skill must not have
 * @param implementing    skill types a skill must all be
 * @param notImplementing skill types a skill must not be
 * @param types           slots a skill must be in, any of them; empty for any slot
 * @param roles           roles a skill must belong to, any of them; empty for any role. A global skill has no role,
 *                        so it never matches a role limit
 */
public record SkillSelector(Set<SkillTag> allOf, Set<SkillTag> noneOf,
                            Set<Class<?>> implementing, Set<Class<?>> notImplementing,
                            Set<SkillType> types, Set<Role> roles) implements Predicate<Skill> {

    public static final SkillSelector ANY = new SkillSelector(Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());

    public SkillSelector {
        allOf = Set.copyOf(allOf);
        noneOf = Set.copyOf(noneOf);
        implementing = Set.copyOf(implementing);
        notImplementing = Set.copyOf(notImplementing);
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
        return new SkillSelector(union(allOf, tags), noneOf, implementing, notImplementing, types, roles);
    }

    public SkillSelector withoutTags(SkillTag... tags) {
        return new SkillSelector(allOf, union(noneOf, tags), implementing, notImplementing, types, roles);
    }

    public SkillSelector implementing(Class<?>... skillTypes) {
        return new SkillSelector(allOf, noneOf, union(implementing, skillTypes), notImplementing, types, roles);
    }

    public SkillSelector notImplementing(Class<?>... skillTypes) {
        return new SkillSelector(allOf, noneOf, implementing, union(notImplementing, skillTypes), types, roles);
    }

    public SkillSelector ofTypes(SkillType... skillTypes) {
        return new SkillSelector(allOf, noneOf, implementing, notImplementing, Set.of(skillTypes), roles);
    }

    public SkillSelector ofRoles(Role... skillRoles) {
        return new SkillSelector(allOf, noneOf, implementing, notImplementing, types, Set.of(skillRoles));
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
        for (Class<?> type : implementing) {
            if (!type.isInstance(skill)) {
                return false;
            }
        }
        for (Class<?> type : notImplementing) {
            if (type.isInstance(skill)) {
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

    private static Set<Class<?>> union(Set<Class<?>> base, Class<?>[] more) {
        final Set<Class<?>> result = new HashSet<>(base);
        result.addAll(List.of(more));
        return result;
    }
}
