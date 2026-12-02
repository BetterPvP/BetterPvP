package me.mykindos.betterpvp.clans.clans.commands;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.AddOutskirtsSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.AdminLogsSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.AllySubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.BankSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.BannerSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.ClaimSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.ClanHelpSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.ClanRecoveryCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.CoreSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.CreateClanSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.DemoteSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.DisbandClanSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.EnemySubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.FarmingInfoSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.GetClansOfPlayerSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.GetPlayersOfClanSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.InfoSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.InviteSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.JoinSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.KickSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.KillLogsSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.LeaveSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.ListSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.LogsSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.NeutralSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.PromoteSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.ProtectionSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.RenameSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.SetCoreSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.SetDominanceSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.SetEnergySubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.SetExpSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.StuckSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.TrustSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.TutorialSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.UnclaimSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.UntrustSubCommand;

/**
 * Every sub-command of {@code /clan}. A new one is added here, and {@code ClanCommandsModuleTest} fails until it is.
 */
@Module
public interface ClanCommandsModule {

    @Binds
    @IntoSet
    ClanSubCommand addOutskirts(AddOutskirtsSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand adminLogs(AdminLogsSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand ally(AllySubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand bank(BankSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand banner(BannerSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand claim(ClaimSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand clanHelp(ClanHelpSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand clanRecoveryCommand(ClanRecoveryCommand command);

    @Binds
    @IntoSet
    ClanSubCommand core(CoreSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand createClan(CreateClanSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand demote(DemoteSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand disbandClan(DisbandClanSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand enemy(EnemySubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand farmingInfo(FarmingInfoSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand getClansOfPlayer(GetClansOfPlayerSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand getPlayersOfClan(GetPlayersOfClanSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand info(InfoSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand invite(InviteSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand join(JoinSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand kick(KickSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand killLogs(KillLogsSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand leave(LeaveSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand list(ListSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand logs(LogsSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand neutral(NeutralSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand promote(PromoteSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand protection(ProtectionSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand rename(RenameSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand setCore(SetCoreSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand setDominance(SetDominanceSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand setEnergy(SetEnergySubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand setExp(SetExpSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand stuck(StuckSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand trust(TrustSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand tutorial(TutorialSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand unclaim(UnclaimSubCommand command);

    @Binds
    @IntoSet
    ClanSubCommand untrust(UntrustSubCommand command);

}
