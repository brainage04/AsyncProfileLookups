package io.github.brainage04.asyncprofilelookups.command.core;

import com.mojang.brigadier.CommandDispatcher;
import io.github.brainage04.asyncprofilelookups.command.BanPardonCommands;
import io.github.brainage04.asyncprofilelookups.command.OpDeOpCommands;
import io.github.brainage04.asyncprofilelookups.command.WhitelistCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public final class ModCommands {
    private ModCommands() {}

    public static void register(
            final CommandDispatcher<CommandSourceStack> dispatcher,
            final Commands.CommandSelection selection) {
        // Vanilla registers these five only when the selection includes dedicated servers
        // (Commands.java:284-300), so an integrated server keeps the tree it had.
        if (selection == Commands.CommandSelection.INTEGRATED) {
            return;
        }
        OpDeOpCommands.register(dispatcher);
        BanPardonCommands.register(dispatcher);
        WhitelistCommands.register(dispatcher);
    }
}
