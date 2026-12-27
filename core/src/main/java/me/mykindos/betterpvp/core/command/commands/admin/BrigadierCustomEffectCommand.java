package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.EntitySelectorArgumentResolver;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@Singleton
@CustomLog
public class BrigadierCustomEffectCommand extends BrigadierCommand {

    private final CommandArgument<EntitySelectorArgumentResolver> targets = CommandArgument.of("living entities", ArgumentTypes::entities);
    private final CommandArgument<EffectType> effect = CommandArgument.of("effect", BPvPArgumentTypes::customEffect);
    private final CommandArgument<Double> duration = CommandArgument.of("duration  (seconds)", () -> DoubleArgumentType.doubleArg(0.05));
    private final CommandArgument<Integer> strength = CommandArgument.of("strength", () -> IntegerArgumentType.integer(1));

    private final EffectManager effectManager;
    @Inject
    public BrigadierCustomEffectCommand(ClientManager clientManager, EffectManager effectManager) {
        super(clientManager, "customeffect", "core.command.custom-effect.description");
        this.effectManager = effectManager;
        anySender(this::give, literal("give"), targets, effect);
        anySender(this::giveForDuration, literal("give"), targets, effect, duration);
        anySender(this::giveWithStrength, literal("give"), targets, effect, duration, strength);
        anySender(this::clearAll, literal("clear"), targets);
        anySender(this::clearEffect, literal("clear"), targets, effect);
    }

    private void give(CommandInput input) throws CommandSyntaxException {
        final CommandSender sender = input.sender();
        final List<Entity> targets = input.get(this.targets).resolve(input.context().getSource());
        final EffectType effectType = input.get(effect);
        doGive(sender, targets, effectType, 30, 1);
    }

    private void giveForDuration(CommandInput input) throws CommandSyntaxException {
        final CommandSender sender = input.sender();
        final List<Entity> targets = input.get(this.targets).resolve(input.context().getSource());
        final EffectType effectType = input.get(effect);
        final double duration = input.get(this.duration);
        doGive(sender, targets, effectType, duration, 1);
    }

    private void giveWithStrength(CommandInput input) throws CommandSyntaxException {
        final CommandSender sender = input.sender();
        final List<Entity> targets = input.get(this.targets).resolve(input.context().getSource());
        final EffectType effectType = input.get(effect);
        final double duration = input.get(this.duration);
        final int strength = input.get(this.strength);
        doGive(sender, targets, effectType, duration, strength);
    }

    private void clearAll(CommandInput input) throws CommandSyntaxException {
        final CommandSender sender = input.sender();
        final List<Entity> targets = input.get(this.targets).resolve(input.context().getSource());
        doClear(sender, targets, null);
    }

    private void clearEffect(CommandInput input) throws CommandSyntaxException {
        final CommandSender sender = input.sender();
        final List<Entity> targets = input.get(this.targets).resolve(input.context().getSource());
        final EffectType effectType = input.get(effect);
        doClear(sender, targets, effectType);
    }

    private void doGive(CommandSender sender, @NotNull List<Entity> entities, @NotNull EffectType effectType, double duration, int strength) {
        List<LivingEntity> livingEntities = entities.stream()
                .filter(LivingEntity.class::isInstance)
                .map(LivingEntity.class::cast)
                .toList();
        livingEntities.forEach(livingEntity -> {
            effectManager.addEffect(livingEntity, effectType, strength, (long) (duration * 1000L));
        });
        Component message;
        if (livingEntities.size() <= 3 && !livingEntities.isEmpty()) {
            List<String> names = livingEntities.stream()
                    .map(livingEntity -> "<yellow>" + livingEntity.getName() + "</yellow>")
                    .toList();
            message = UtilMessage.deserialize("<yellow>%s</yellow> applied <white>%s %s</white> to %s for <green>%s</green> seconds",
                    sender.getName(), effectType.getName(), strength, UtilFormat.getConjunctiveString(names), duration);
        } else {
            message = UtilMessage.deserialize("<yellow>%s</yellow> applied <white>%s %s</white> to <green>%s</green> entities for <green>%s</green> seconds",
                    sender.getName(), effectType.getName(), strength, livingEntities.size(), duration);
        }
        clientManager.sendMessageToRank("Effect", message, Rank.HELPER);
    }

    private void doClear(CommandSender sender, @NotNull List<Entity> entities, @Nullable EffectType effectType) {
        List<LivingEntity> livingEntities = entities.stream()
                .filter(LivingEntity.class::isInstance)
                .map(LivingEntity.class::cast)
                .toList();
        livingEntities.forEach(livingEntity -> {
            if (effectType == null) {
                effectManager.removeAllEffects(livingEntity);
            } else {
                effectManager.removeEffect(livingEntity, effectType);
            }

        });
        Component message;
        if (livingEntities.size() <= 3 && !livingEntities.isEmpty()) {
            List<String> names = livingEntities.stream()
                    .map(livingEntity -> "<yellow>" + livingEntity.getName() + "</yellow>")
                    .toList();
            if (effectType == null) {
                message = UtilMessage.deserialize("<yellow>%s</yellow> removed all effects from %s",
                        sender.getName(), UtilFormat.getConjunctiveString(names));
            } else {
                message = UtilMessage.deserialize("<yellow>%s</yellow> removed <white>%s</white> from %s",
                        sender.getName(), effectType.getName(), UtilFormat.getConjunctiveString(names));
            }

        } else {
            if (effectType == null) {
                message = UtilMessage.deserialize("<yellow>%s</yellow> removed all effects from <green>%s</green> entities",
                        sender.getName(), livingEntities.size());
            } else {
                message = UtilMessage.deserialize("<yellow>%s</yellow> removed <white>%s</white> from <green>%s</green> entities",
                        sender.getName(), effectType.getName(), livingEntities.size());
            }
        }
        clientManager.sendMessageToRank("Effect", message, Rank.HELPER);
    }
}
