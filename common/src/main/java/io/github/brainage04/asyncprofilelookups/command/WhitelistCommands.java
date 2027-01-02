package io.github.brainage04.asyncprofilelookups.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.server.commands.WhitelistCommand;

/**
 * Puts {@code /whitelist add} and {@code /whitelist remove} on the async path. Vanilla's own {@code
 * addPlayers} and {@code removePlayers} still apply the answer, so the entries, the messages, the
 * "already whitelisted" failures and {@code remove}'s {@code kickUnlistedPlayers} stay vanilla's.
 *
 * <p>Only the two {@code targets} nodes are replaced: {@code on}, {@code off}, {@code list} and
 * {@code reload} are registered by vanilla and never look a name up.
 */
public final class WhitelistCommands {
    private WhitelistCommands() {}

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(whitelist());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> whitelist() {
        return Commands.literal("whitelist")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                .then(
                        Commands.literal("add")
                                .then(
                                        Commands.argument(
                                                        "targets",
                                                        GameProfileArgument.gameProfile())
                                                .executes(
                                                        context ->
                                                                AsyncProfileHook.execute(
                                                                        context,
                                                                        "targets",
                                                                        WhitelistCommand
                                                                                ::addPlayers))))
                .then(
                        Commands.literal("remove")
                                .then(
                                        Commands.argument(
                                                        "targets",
                                                        GameProfileArgument.gameProfile())
                                                .executes(
                                                        context ->
                                                                AsyncProfileHook.execute(
                                                                        context,
                                                                        "targets",
                                                                        WhitelistCommand
                                                                                ::removePlayers))));
    }
}
