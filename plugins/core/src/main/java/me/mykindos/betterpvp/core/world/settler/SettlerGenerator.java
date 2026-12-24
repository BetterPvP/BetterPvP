package me.mykindos.betterpvp.core.world.settler;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Rolls new settlers. The template fixes rarity, kind and source, and the rest comes from the table: a name and a
 * history line for the source.
 */
@Singleton
public class SettlerGenerator {

    @Inject
    public SettlerGenerator() {
    }

    public @NotNull Settler roll(@NotNull SettlerTemplate template, @NotNull SettlerTable table, @NotNull Random random) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setRarity(template.getRarity());
        settler.setKind(template.getKind());
        settler.setName(name(table, random, settler.getId()));

        final List<String> histories = table.getHistories().getOrDefault(template.getSource(), List.of());
        if (!histories.isEmpty()) {
            settler.setHistory(pick(histories, random));
            settler.setHistoryArgs(new ArrayList<>(template.getHistoryArgs()));
        }


        return settler;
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
