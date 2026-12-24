package me.mykindos.betterpvp.core.world.settler;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Rolls new settlers. The template fixes rarity, profession and source, and the rest comes from the table: a name, a
 * history line for the source, and a specialty of the profession.
 */
@Singleton
public class SettlerGenerator {

    private final ProfessionRegistry professions;

    @Inject
    public SettlerGenerator(@NotNull ProfessionRegistry professions) {
        this.professions = professions;
    }

    public @NotNull Settler roll(@NotNull SettlerTemplate template, @NotNull SettlerTable table, @NotNull Random random) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setRarity(template.getRarity());
        settler.setName(name(table, random, settler.getId()));

        final List<String> histories = table.getHistories().getOrDefault(template.getSource(), List.of());
        if (!histories.isEmpty()) {
            settler.setHistory(pick(histories, random));
            settler.setHistoryArgs(new ArrayList<>(template.getHistoryArgs()));
        }

        if (template.getProfession() != null) {
            final Profession profession = professions.find(template.getProfession())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown profession " + template.getProfession()));
            settler.setProfession(profession.getId());
            if (!profession.getSpecialties().isEmpty()) {
                settler.setSpecialty(pick(profession.getSpecialties(), random));
            }
        }

        return settler;
    }

    /** Whether {@code profession} is registered, so a roll with it won't throw. */
    public boolean knows(@NotNull String profession) {
        return professions.find(profession).isPresent();
    }

    private static @NotNull String name(@NotNull SettlerTable table, @NotNull Random random, @NotNull UUID id) {
        if (table.getFirstNames().isEmpty()) {
            return id.toString().substring(0, 8);
        }
        final String first = pick(table.getFirstNames(), random);
        return table.getBynames().isEmpty() ? first : first + " " + pick(table.getBynames(), random);
    }

    private static <T> @NotNull T pick(@NotNull List<T> options, @NotNull Random random) {
        return options.get(random.nextInt(options.size()));
    }
}
