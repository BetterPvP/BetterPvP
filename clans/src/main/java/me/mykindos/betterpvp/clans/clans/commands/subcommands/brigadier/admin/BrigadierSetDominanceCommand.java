package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.arguments.types.clan.ClanArgument;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;


@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierSetDominanceCommand extends ClanBrigadierCommand {

    private final CommandArgument<Clan> targetClan = CommandArgument.of("Target Clan", this::enemyClan);
    private final CommandArgument<Double> dominance = CommandArgument.of("Dominance", () -> DoubleArgumentType.doubleArg(-100.0, 100.0))
            .requires(this::executorHasAClan);

    @Inject
    protected BrigadierSetDominanceCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "setdominance", "clans.command.set-dominance.description");
        clanOnly(this::run, targetClan, dominance);
    }

    private void run(ClanInput input) throws CommandSyntaxException {
        Clan targetClan = input.get(this.targetClan);
        double newDominance = input.get(dominance);

        Clan originClan = input.clan();
        applyNewDominance(targetClan, originClan, newDominance);
    }

    private void applyNewDominance(Clan target, Clan origin, double newDominance) throws CommandSyntaxException {
        // A clan's own entry holds its dominance over the other clan
        final Clan gainingClan = newDominance > 0 ? origin : target;
        final Clan losingClan = newDominance > 0 ? target : origin;

        final double actualDominance = Math.abs(newDominance);

        final ClanEnemy gainingEntry = gainingClan.getEnemy(losingClan).orElseThrow(() -> ClanArgumentException.CLAN_NOT_ENEMY_OF_CLAN.create(gainingClan, losingClan));
        final ClanEnemy losingEntry = losingClan.getEnemy(gainingClan).orElseThrow(() -> ClanArgumentException.CLAN_NOT_ENEMY_OF_CLAN.create(losingClan, gainingClan));

        gainingEntry.setDominance(actualDominance);
        losingEntry.setDominance(0);

        clanManager.getRepository().updateDominance(gainingClan, gainingEntry);
        clanManager.getRepository().updateDominance(losingClan, losingEntry);

        gainingClan.messageClan("clans.command.clan.set-dominance.clan-notification", new Object[]{
                Component.text(losingClan.getName(), NamedTextColor.RED), Component.text(actualDominance + "%", NamedTextColor.GREEN)}, null, true);
        losingClan.messageClan("clans.command.clan.set-dominance.target-notification", new Object[]{
                Component.text(gainingClan.getName(), NamedTextColor.RED), Component.text("-" + actualDominance + "%", NamedTextColor.RED)}, null, true);
    }

    private ClanArgument enemyClan() {
        return ClanArgument.ofRelation("Enemy Clan", clanManager, (origin, target) -> {
            if (!origin.isEnemy(target)) {
                throw ClanArgumentException.CLAN_NOT_ENEMY_OF_CLAN.create(origin, target);
            }
        });
    }
}
