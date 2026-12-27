package me.mykindos.betterpvp.champions.champions.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Optional;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;

/**
 * Prints a skill's description at a level, level 1 by default. Skill names use {@code _} for spaces.
 */
@Singleton
public class SkillDescription extends BrigadierCommand {

    private final CommandArgument<String> skill;
    private final CommandArgument<Integer> level = CommandArgument.of("level", () -> IntegerArgumentType.integer(0));

    private final ChampionsSkillManager skillManager;

    @Inject
    public SkillDescription(ClientManager clientManager, ChampionsSkillManager skillManager) {
        super(clientManager, "skilldescription", "champions.command.skill-description.description");
        this.skillManager = skillManager;
        this.skill = CommandArgument.of("skill", StringArgumentType::word)
                .suggestsWith((context, builder) -> {
                    skillManager.getObjects().keySet().stream()
                            .map(name -> name.replace(" ", "_"))
                            .filter(name -> name.toLowerCase().contains(builder.getRemainingLowerCase()))
                            .forEach(builder::suggest);
                    return builder.buildFuture();
                });
        anySender(input -> describe(input.sender(), input.get(skill), 1), skill);
        anySender(input -> describe(input.sender(), input.get(skill),
                input.get(level)), skill, level);
    }

    private void describe(CommandSender sender, String skillName, int level) {
        final Optional<Skill> skillOptional = skillManager.getObject(skillName.replace("_", " "));
        if (skillOptional.isEmpty()) {
            UtilMessage.message(sender, "core.prefix.skills", "champions.command.skilldescription.invalid-skill",
                    Component.text(skillName, NamedTextColor.YELLOW));
            return;
        }
        final Skill skill = skillOptional.get();
        if (level > skill.getMaxLevel() + 1) {
            UtilMessage.message(sender, "core.prefix.skill", "champions.command.skilldescription.invalid-number",
                    Component.text(skillName, NamedTextColor.GREEN), Component.text("1", NamedTextColor.GREEN),
                    Component.text(String.valueOf(skill.getMaxLevel() + 1), NamedTextColor.GREEN));
            return;
        }
        Component component = Component.empty()
                .append(skill.getDisplayName().color(NamedTextColor.YELLOW))
                .append(Component.text(" ("))
                .append(Component.text(level, NamedTextColor.GREEN))
                .append(Component.text(")"));
        for (Component line : skill.getDescription(level)) {
            component = component.appendNewline().append(line.colorIfAbsent(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        UtilMessage.message(sender, "core.prefix.skill", component);
    }
}
