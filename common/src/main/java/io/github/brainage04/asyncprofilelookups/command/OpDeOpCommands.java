package io.github.brainage04.asyncprofilelookups.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.server.commands.DeOpCommands;
import net.minecraft.server.commands.OpCommand;

/**
 * Puts {@code /op} and {@code /deop} on the async path. Vanilla's own {@code opPlayers} and {@code
 * deopPlayers} still apply the answer, so the messages, the "already an operator" failure and
 * {@code deop}'s {@code kickUnlistedPlayers} stay vanilla's.
 */
public final class OpDeOpCommands {
    private OpDeOpCommands() {}

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(op());
        dispatcher.register(deop());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op() {
        return Commands.literal("op")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                .then(
                        Commands.argument("targets", GameProfileArgument.gameProfile())
                                .executes(
                                        context ->
                                                AsyncProfileHook.execute(
                                                        context, "targets", OpCommand::opPlayers)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> deop() {
        return Commands.literal("deop")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                .then(
                        Commands.argument("targets", GameProfileArgument.gameProfile())
                                .executes(
                                        context ->
                                                AsyncProfileHook.execute(
                                                        context,
                                                        "targets",
                                                        DeOpCommands::deopPlayers)));
    }
}
