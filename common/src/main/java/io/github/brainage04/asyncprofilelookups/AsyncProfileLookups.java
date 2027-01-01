package io.github.brainage04.asyncprofilelookups;

import io.github.brainage04.asyncprofilelookups.command.core.ModCommands;
import io.github.brainage04.brainagelib.feedback.ModFeedback;
import io.github.brainage04.brainagelib.help.ServerModHelpEntry;
import io.github.brainage04.brainagelib.help.ServerModHelpRegistry;
import io.github.brainage04.brainagelib.platform.IServerPlatform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AsyncProfileLookups {
    public static final String MOD_ID = "asyncprofilelookups";
    public static final String MOD_NAME = "AsyncProfileLookups";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);
    public static final ModFeedback FEEDBACK = ModFeedback.create(MOD_NAME);

    private AsyncProfileLookups() {}

    public static void initialize() {
        ServerModHelpRegistry.register(
                ServerModHelpEntry.playerOnly(
                        MOD_ID,
                        MOD_NAME,
                        "Looks up unknown player names without stopping the server.",
                        "/asyncprofilelookups help"));
        IServerPlatform.get()
                .onRegisterCommands(
                        (dispatcher, context, selection) ->
                                ModCommands.register(dispatcher, selection));
    }
}
