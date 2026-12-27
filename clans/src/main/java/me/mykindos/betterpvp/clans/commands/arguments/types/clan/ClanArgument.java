package me.mykindos.betterpvp.clans.commands.arguments.types.clan;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.argument.CustomArgumentType;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Prompts the sender with the Clans that pass a check, guarantees a valid Clan return.
 * Without a player executor, such as from console, every Clan passes.
 */
@Singleton
public class ClanArgument extends BPvPArgumentType<Clan, String> implements CustomArgumentType.Converted<Clan, String> {
    private final ClanManager clanManager;
    private final Check<Player> check;

    /**
     * Decides whether a target {@link Clan} can be named by an executor, given as a {@link Player} or their {@link Clan}.
     */
    @FunctionalInterface
    public interface Check<T> {
        /**
         * @throws CommandSyntaxException if the target is invalid
         */
        void check(T executor, Clan target) throws CommandSyntaxException;
    }

    @Inject
    protected ClanArgument(ClanManager clanManager) {
        this("Clan", clanManager, (executor, target) -> { });
    }

    public ClanArgument(String name, ClanManager clanManager, Check<Player> check) {
        super(name);
        this.clanManager = clanManager;
        this.check = check;
    }

    /**
     * @param check compares the executor's {@link Clan} to the target. Skipped when the executor has no {@link Clan}.
     */
    public static ClanArgument ofRelation(String name, ClanManager clanManager, Check<Clan> check) {
        return new ClanArgument(name, clanManager, (executor, target) -> {
            final Optional<Clan> executorClan = clanManager.getClanByPlayer(executor);
            if (executorClan.isPresent()) {
                check.check(executorClan.get(), target);
            }
        });
    }

    /**
     * Converts the value from the native type to the custom argument type.
     *
     * @param nativeType native argument provided value
     * @return converted value
     * @throws CommandSyntaxException if an exception occurs while parsing
     */
    @Override
    public @NotNull Clan convert(@NotNull String nativeType) throws CommandSyntaxException {
        return clanManager.getClanByName(nativeType).orElseThrow(() -> ClanArgumentException.UNKNOWN_CLAN_NAME_EXCEPTION.create(nativeType));
    }

    /**
     * Converts the value from the native type to the custom argument type.
     * <p>
     * This method provides the command source for additional context when converting. You
     * may have to do your own {@code instanceof} checks for {@link CommandSourceStack}.
     *
     * @param nativeType native argument provided value
     * @param source     source of the command
     * @return converted value
     * @throws CommandSyntaxException if an exception occurs while parsing
     */
    @Override
    public <S> @NotNull Clan convert(@NotNull String nativeType, @NotNull S source) throws CommandSyntaxException {
        final Clan target = clanManager.getClanByName(nativeType).orElseThrow(() -> ClanArgumentException.UNKNOWN_CLAN_NAME_EXCEPTION.create(nativeType));
        if (!(source instanceof final CommandSourceStack sourceStack)) return target;

        final @Nullable Player executor = executingPlayer(sourceStack);
        if (executor == null) return target;

        check.check(executor, target);

        return target;
    }

    /**
     * Gets the native type that this argument uses,
     * the type that is sent to the client.
     *
     * @return native argument type
     */
    @Override
    public @NotNull ArgumentType<String> getNativeType() {
        return StringArgumentType.string();
    }

    /**
     * Provides a list of suggestions to show to the client.
     *
     * @param context command context
     * @param builder suggestion builder
     * @return suggestions
     */
    @Override
    public <S> @NotNull CompletableFuture<Suggestions> listSuggestions(@NotNull CommandContext<S> context, @NotNull SuggestionsBuilder builder) {
        if (!(context.getSource() instanceof final CommandSourceStack sourceStack)) return super.listSuggestions(context, builder);

        final @Nullable Player executor = executingPlayer(sourceStack);
        clanManager.getObjects().values().stream()
                .filter(clan -> {
                    if (executor == null) return true;
                    try {
                        check.check(executor, clan);
                        return true;
                    } catch (CommandSyntaxException ignored) {
                        return false;
                    }
                })
                .map(Clan::getName)
                .filter(name -> name.toLowerCase().contains(builder.getRemainingLowerCase()))
                .forEach(builder::suggest);
        return builder.buildFuture();
    }
}
