package me.mykindos.betterpvp.progression.profession.skill;

import com.google.common.base.Preconditions;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;

public class ProfessionSkillNode extends ProfessionNode {

    ProfessionSkillNode(String id, IProfessionSkill skill, Progression progression, ProfessionProfileManager profileManager) {
        super(id, progression, profileManager);
        this.skill = Preconditions.checkNotNull(skill);
    }

    @Override
    public boolean isGlowing() {
        return true;
    }
}
