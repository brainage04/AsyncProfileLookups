package io.github.brainage04.asyncprofilelookups.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.MessageArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.BanPlayerCommands;
import net.minecraft.server.commands.PardonCommand;

/**
 * Puts {@code /ban} and {@code /pardon} on the async path. Vanilla's own {@code banPlayers} and
 * {@code pardonPlayers} still apply the answer, so the ban entry, the reason, the disconnect and
 * the "already banned" failure stay vanilla's.
 */
public final class BanPardonCommands {
    private BanPardonCommands() {}

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(ban());
        dispatcher.register(pardon());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> ban() {
        return Commands.literal("ban")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                .then(
                        Commands.argument("targets", GameProfileArgument.gameProfile())
                                .executes(
                                        context ->
                                                AsyncProfileHook.execute(
                                                        context,
                                                        "targets",
                                                        (source, players) ->
                                                                BanPlayerCommands.banPlayers(
                                                                        source, players, null)))
                                .then(
                                        Commands.argument("reason", MessageArgument.message())
                                                .executes(
                                                        context -> {
                                                            // Read now, so a bad reason fails the
                                                            // command rather than the late answer.
                                                            final Component reason =
                                                                    MessageArgument.getMessage(
                                                                            context, "reason");
                                                            return AsyncProfileHook.execute(
                                                                    context,
                                                                    "targets",
                                                                    (source, players) ->
                                                                            BanPlayerCommands
                                                                                    .banPlayers(
                                                                                            source,
                                                                                            players,
                                                                                            reason));
                                                        })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> pardon() {
        return Commands.literal("pardon")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                .then(
                        Commands.argument("targets", GameProfileArgument.gameProfile())
                                .executes(
                                        context ->
                                                AsyncProfileHook.execute(
                                                        context,
                                                        "targets",
                                                        PardonCommand::pardonPlayers)));
    }
}
