package io.github.brainage04.asyncprofilelookups.command.core;

import com.mojang.brigadier.CommandDispatcher;
import io.github.brainage04.asyncprofilelookups.AsyncProfileLookups;
import io.github.brainage04.asyncprofilelookups.command.BanPardonCommands;
import io.github.brainage04.asyncprofilelookups.command.OpDeOpCommands;
import io.github.brainage04.asyncprofilelookups.command.WhitelistCommands;
import io.github.brainage04.brainagelib.help.HelpPage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public final class ModCommands {
    private ModCommands() {}

    public static void register(
            final CommandDispatcher<CommandSourceStack> dispatcher,
            final Commands.CommandSelection selection) {
        final HelpPage help =
                HelpPage.create(AsyncProfileLookups.FEEDBACK, AsyncProfileLookups.MOD_ID)
                        .heading("Player name lookups:")
                        .line(
                                "On dedicated servers, unknown names are looked up in the background.")
                        .line("After 30 seconds, a late answer will not run the command.");
        // Never install the five dedicated-server commands on an integrated server.
        if (selection == Commands.CommandSelection.INTEGRATED) {
            help.register(dispatcher);
            return;
        }
        OpDeOpCommands.register(dispatcher);
        BanPardonCommands.register(dispatcher);
        WhitelistCommands.register(dispatcher);
        help.operatorCommand("/op <player>", "grant operator permissions")
                .operatorCommand("/deop <player>", "remove operator permissions")
                .operatorCommand("/ban <player> [reason]", "ban a player")
                .operatorCommand("/pardon <player>", "remove a player ban")
                .operatorCommand("/whitelist <add|remove> <player>", "update the whitelist")
                .register(dispatcher);
    }
}
