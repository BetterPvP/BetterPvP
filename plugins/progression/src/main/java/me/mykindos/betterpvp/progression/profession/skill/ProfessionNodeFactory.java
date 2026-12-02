package me.mykindos.betterpvp.progression.profession.skill;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import net.kyori.adventure.key.Key;

import java.util.Map;
import java.util.Set;

/**
 * Builds the nodes a skill tree file describes, with what each node needs to run.
 */
@Singleton
public class ProfessionNodeFactory {

    private final Progression progression;
    private final ProfessionProfileManager profileManager;
    private final Provider<ProfessionNodeManager> nodeManager;
    private final RecipeRegistries recipeRegistries;

    @Inject
    ProfessionNodeFactory(Progression progression, ProfessionProfileManager profileManager,
                          Provider<ProfessionNodeManager> nodeManager, RecipeRegistries recipeRegistries) {
        this.progression = progression;
        this.profileManager = profileManager;
        this.nodeManager = nodeManager;
        this.recipeRegistries = recipeRegistries;
    }

    public ProfessionSkillNode skillNode(String id, IProfessionSkill skill) {
        return new ProfessionSkillNode(id, skill, progression, profileManager);
    }

    /**
     * An attribute node that reads its attributes from the profession's config file.
     */
    public ProfessionAttributeNode attributeNode(String id) {
        return new ProfessionAttributeNode(id, progression, profileManager, nodeManager.get());
    }

    public ProfessionAttributeNode attributeNode(String id, int maxLevel,
                                                 Map<IProfessionAttribute, ProfessionAttributeNode.AttributeConfig> attributes) {
        return new ProfessionAttributeNode(id, maxLevel, attributes, progression, profileManager, nodeManager.get());
    }

    public ProfessionRecipeNode recipeNode(String id, Set<Key> recipes) {
        return new ProfessionRecipeNode(id, recipes, progression, profileManager, recipeRegistries);
    }

}
