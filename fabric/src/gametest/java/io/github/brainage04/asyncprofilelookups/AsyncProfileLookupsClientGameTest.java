package io.github.brainage04.asyncprofilelookups;

import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Films the /op lookup blocking vanilla and running off-thread with Async Profile Lookups. */
@SuppressWarnings("UnstableApiUsage")
public final class AsyncProfileLookupsClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                "Async Profile Lookups showcase GameTest",
                server -> server.runOnServer(AsyncProfileLookupsFilmServer::buildStage),
                server -> {
                    try {
                        ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                        server.runOnServer(AsyncProfileLookupsFilmServer::preparePlayer);
                        server.runOnServer(
                                minecraftServer ->
                                        AsyncProfileLookupsFilmServer.installSlowLookup(
                                                minecraftServer, true));
                        ClientGameTestWaits.waitForWholeView(context, 15, 600);
                        ClientGameTestCommands.clearChat(context);

                        ClientGameTestRecorder.showStep(
                                context,
                                "vanilla-op",
                                "/op, Async Profile Lookups off",
                                "Vanilla behavior (the server stops until the lookup answers)");
                        context.waitTicks(15);
                        ClientGameTestCommands.typeCommand(
                                context, "/op " + AsyncProfileLookupsFilmServer.LOOKED_UP_NAME);
                        ClientGameTestCommands.awaitChat(
                                context,
                                400,
                                "Made "
                                        + AsyncProfileLookupsFilmServer.LOOKED_UP_NAME
                                        + " a server operator");
                        context.waitTicks(20);

                        server.runOnServer(AsyncProfileLookupsFilmServer::deopFilmedOperator);
                        server.runOnServer(
                                minecraftServer ->
                                        AsyncProfileLookupsFilmServer.installSlowLookup(
                                                minecraftServer, false));
                        ClientGameTestRecorder.showStep(
                                context,
                                "async-op",
                                "/op, Async Profile Lookups on",
                                "The server keeps running while the lookup answers");
                        context.waitTicks(15);
                        ClientGameTestCommands.clearChat(context);
                        ClientGameTestCommands.typeCommand(
                                context, "/op " + AsyncProfileLookupsFilmServer.LOOKED_UP_NAME);
                        ClientGameTestCommands.awaitChat(
                                context,
                                400,
                                "Looking up "
                                        + AsyncProfileLookupsFilmServer.LOOKED_UP_NAME
                                        + "...",
                                "Made "
                                        + AsyncProfileLookupsFilmServer.LOOKED_UP_NAME
                                        + " a server operator");
                        context.waitTicks(30);
                    } finally {
                        server.runOnServer(AsyncProfileLookupsFilmServer::reset);
                    }
                });
    }
}
