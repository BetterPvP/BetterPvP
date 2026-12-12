package me.mykindos.betterpvp.progression.profession.skill;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.ProfessionHandler;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Singleton
@CustomLog
public class ProfessionNodeManager extends Manager<String, ProfessionNode> {

    private final Progression progression;
    private final List<ProfessionHandler> handlers;
    private final Provider<SkillTreeAccessProvider> accessProviderProvider;
    @Getter
    private final ProfessionNodeFactory nodeFactory;
    private final Provider<Set<IProfessionSkill>> skills;
    private final Provider<Set<IProfessionAttribute>> attributes;
    private final Map<String, IProfessionSkill> skillsByNodeId = new HashMap<>();
    private final Map<String, IProfessionAttribute> attributesByNodeId = new HashMap<>();

    @Inject
    ProfessionNodeManager(Progression progression, FishingHandler fishingHandler,
                          WoodcuttingHandler woodcuttingHandler, MiningHandler miningHandler,
                          Provider<SkillTreeAccessProvider> accessProviderProvider, ProfessionNodeFactory nodeFactory,
                          Provider<Set<IProfessionSkill>> skills, Provider<Set<IProfessionAttribute>> attributes) {
        this.progression = progression;
        this.handlers = List.of(fishingHandler, woodcuttingHandler, miningHandler);
        this.accessProviderProvider = accessProviderProvider;
        this.nodeFactory = nodeFactory;
        this.skills = skills;
        this.attributes = attributes;
    }

    public void loadNodeRegistry() {
        skillsByNodeId.clear();
        attributesByNodeId.clear();

        for (IProfessionSkill skill : skills.get()) {
            skillsByNodeId.put(nodeId(skill), skill);
        }
        for (IProfessionAttribute attribute : attributes.get()) {
            attributesByNodeId.put(normalizeAttributeNodeId(nodeId(attribute)), attribute);
        }

        log.info("Loaded {} profession skills and {} profession attributes into node registry", skillsByNodeId.size(), attributesByNodeId.size()).submit();
    }

    private static String nodeId(Object node) {
        final NodeId nodeId = node.getClass().getAnnotation(NodeId.class);
        if (nodeId == null) {
            throw new IllegalStateException(node.getClass().getName() + " is bound as a profession node but has no @NodeId");
        }
        return nodeId.value();
    }

    public void loadSkills() {
        for (ProfessionHandler handler : handlers) {
            String profession = handler.getName();
            List<ProfessionNode> nodes = handler.getNodeLoaderStrategy().loadNodes(progression, profession);
            for (ProfessionNode node : nodes) {
                addObject(node.getName(), node);
            }
            Set<IProfessionSkill> skills = nodes.stream()
                    .map(ProfessionNode::getSkill)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            for (IProfessionSkill skill : skills) {
                if (skill instanceof ProfessionSkill professionSkill) {
                    professionSkill.initialize(profession);
                    professionSkill.loadSkillConfig();
                }
            }
            log.info("Loaded " + nodes.size() + " profession nodes for " + profession).submit();
        }

        log.info("Loaded " + objects.size() + " profession nodes").submit();
        progression.saveConfig();
        accessProviderProvider.get().rebuildIndex();
    }

    public void reload() {
        getObjects().clear();
        loadNodeRegistry();
        loadSkills();
    }

    public void reloadSkills() {
        getObjects().values().forEach(ProfessionNode::reload);
    }

    public Optional<ProfessionNode> getSkill(String name) {
        return Optional.ofNullable(objects.get(name));
    }

    public Optional<IProfessionSkill> getSkillByNodeId(String id) {
        return Optional.ofNullable(skillsByNodeId.get(id));
    }

    /**
     * The registered skill of exactly this class, for skill trees that name skills by class.
     */
    public Optional<IProfessionSkill> getSkillByClass(Class<?> type) {
        return skillsByNodeId.values().stream().filter(skill -> skill.getClass() == type).findFirst();
    }

    public Optional<IProfessionAttribute> getAttributeByNodeId(String id) {
        return Optional.ofNullable(attributesByNodeId.get(normalizeAttributeNodeId(id)));
    }

    private String normalizeAttributeNodeId(String id) {
        return id.toLowerCase(Locale.ROOT);
    }
}
