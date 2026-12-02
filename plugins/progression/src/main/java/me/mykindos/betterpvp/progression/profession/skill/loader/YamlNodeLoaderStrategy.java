package me.mykindos.betterpvp.progression.profession.skill.loader;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.skill.IProfessionSkill;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionAttributeNode;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNode;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionSkill;

import java.util.ArrayList;
import java.util.List;

@CustomLog
public class YamlNodeLoaderStrategy implements NodeLoaderStrategy {

    private final ProfessionNodeManager nodeManager;

    public YamlNodeLoaderStrategy(ProfessionNodeManager nodeManager) {
        this.nodeManager = nodeManager;
    }

    @Override
    public List<ProfessionNode> loadNodes(Progression progression, String profession) {
        List<ProfessionNode> nodes = new ArrayList<>();
        String professionName = profession.toLowerCase();
        ExtendedYamlConfiguration config = progression.getConfig("professions/" + professionName + "/" + professionName);
        var nodesSection = config.getConfigurationSection("nodes");

        if (nodesSection == null) {
            return nodes;
        }

        for (String nodeName : nodesSection.getKeys(false)) {
            String classPath = null;
            var nodeSection = nodesSection.getConfigurationSection(nodeName);
            if (nodeSection != null) {
                classPath = nodeSection.getString("class");
            }

            if (classPath == null || classPath.isEmpty()) {
                log.error("No class path defined for node {} in profession {}", nodeName, professionName).submit();
                continue;
            }

            Class<?> nodeClass = findNodeClass(nodeName, classPath);
            if (nodeClass == null) {
                continue;
            }

            ProfessionNode node = createNodeInstance(nodeClass, nodeName);
            if (node == null) {
                continue;
            }

            node.initialize(profession);
            nodes.add(node);
        }

        return nodes;
    }

    private Class<?> findNodeClass(String nodeName, String classPath) {
        try {
            return Class.forName(classPath);
        } catch (ClassNotFoundException e) {
            log.error("Could not find class {} for node {}", classPath, nodeName).submit();
            return null;
        }
    }

    private ProfessionNode createNodeInstance(Class<?> nodeClass, String nodeName) {
        if (ProfessionSkill.class.isAssignableFrom(nodeClass)) {
            final IProfessionSkill skill = nodeManager.getSkillByClass(nodeClass).orElse(null);
            if (skill == null) {
                log.error("Skill {} for node {} has no @NodeId, so it is not registered", nodeClass.getName(), nodeName).submit();
                return null;
            }
            return nodeManager.getNodeFactory().skillNode(nodeName, skill);
        }

        if (nodeClass == ProfessionAttributeNode.class) {
            return nodeManager.getNodeFactory().attributeNode(nodeName);
        }

        log.error("Class {} is not a profession skill or ProfessionAttributeNode", nodeClass.getName()).submit();
        return null;
    }
}
