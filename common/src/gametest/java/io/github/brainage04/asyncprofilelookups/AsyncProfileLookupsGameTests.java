package io.github.brainage04.asyncprofilelookups;

import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.asyncprofilelookups.command.AsyncProfileHook;
import io.github.brainage04.asyncprofilelookups.command.core.ModCommands;
import io.github.brainage04.brainagelib.gametest.CapturedCommandOutput;
import io.github.brainage04.brainagelib.gametest.CommandAnswers;
import io.github.brainage04.brainagelib.lookup.CommandRateLimit;
import io.github.brainage04.brainagelib.lookup.NameLookup;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.CachedUserNameToIdResolver;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.server.players.UserWhiteListEntry;

public final class AsyncProfileLookupsGameTests {
    private static final String PREFIX = "[AsyncProfileLookups] ";

    private AsyncProfileLookupsGameTests() {}

    /**
     * Vanilla registers the five hooked commands only when the selection includes dedicated servers
     * ({@code Commands.java:284-300}), so an integrated server must keep the tree it had.
     */
    public static void anIntegratedServerKeepsTheTreeItHad(final GameTestHelper helper) {
        final CommandDispatcher<CommandSourceStack> integrated = new CommandDispatcher<>();
        ModCommands.register(integrated, Commands.CommandSelection.INTEGRATED);
        helper.assertTrue(
                integrated.getRoot().getChild("op") == null,
                "An integrated server must not gain /op");
        helper.assertTrue(
                integrated.getRoot().getChild("deop") == null,
                "An integrated server must not gain /deop");
        final CommandDispatcher<CommandSourceStack> dedicated = new CommandDispatcher<>();
        ModCommands.register(dedicated, Commands.CommandSelection.DEDICATED);
        helper.assertTrue(
                dedicated.getRoot().getChild("op") != null, "A dedicated server must get /op");
        helper.succeed();
    }

    /**
     * On a server that does not authenticate, a name Mojang does not know gets the offline id, as
     * vanilla does ({@code CachedUserNameToIdResolver.java:72-74}). The test flips the server's
     * {@code usesAuthentication()}, which is what the mod reads; vanilla's resolver reads its own
     * {@code resolveOfflineUsers}, set once from the same value ({@code DedicatedServer.java:243}).
     */
    public static void anUnknownNameGetsTheOfflineIdOnAnOfflineServer(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final boolean online = server.usesAuthentication();
        server.setUsesAuthentication(false);
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.NOT_FOUND, null),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            // A mixed-case name, because vanilla builds the id from the lowercased name
            // (CachedUserNameToIdResolver.java:103,118) and the id's hash is case-sensitive.
            helper.assertTrue(
                    execute(helper, output, "op AplOffline") == 1,
                    "The command must answer at once");
            helper.assertTrue(
                    opped(server, "aploffline"),
                    "An offline server must op the offline id, got " + output.messageTexts());
            helper.assertTrue(
                    server.services()
                            .nameToIdCache()
                            .get(UUIDUtil.createOfflinePlayerUUID("aploffline"))
                            .isPresent(),
                    "The offline id must be vanilla's, built from the lowercased name");
            helper.succeed();
        } finally {
            server.setUsesAuthentication(online);
            NameLookup.reset(server);
        }
    }

    /**
     * On an authenticating server the same answer is still refused, with the message. The name
     * check ignores case, so it fails if the offline branch runs here: that branch writes the
     * lowercased name.
     */
    public static void anUnknownNameIsRefusedOnAnOnlineServer(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final boolean online = server.usesAuthentication();
        server.setUsesAuthentication(true);
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.NOT_FOUND, null),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            execute(helper, output, "op AplOnlineNobody");
            helper.assertTrue(
                    !opped(server, "AplOnlineNobody"),
                    "An online server must not op a name Mojang does not know, ops="
                            + Arrays.toString(server.getPlayerList().getOpNames()));
            helper.assertTrue(
                    output.messageTexts()
                            .contains(PREFIX + "Mojang has no player named 'AplOnlineNobody'."),
                    "The source must be told the name is unknown, got " + output.messageTexts());
            helper.succeed();
        } finally {
            server.setUsesAuthentication(online);
            NameLookup.reset(server);
        }
    }

    /**
     * A request that failed is not a name Mojang does not know, so an authenticating server says so
     * and changes nothing.
     */
    public static void aFailedLookupIsRefusedOnAnOnlineServer(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final boolean online = server.usesAuthentication();
        server.setUsesAuthentication(true);
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            execute(helper, output, "op AplFailed");
            helper.assertTrue(
                    !opped(server, "AplFailed"),
                    "A failed lookup must not op anything, ops="
                            + Arrays.toString(server.getPlayerList().getOpNames()));
            helper.assertTrue(
                    output.messageTexts()
                            .contains(
                                    PREFIX
                                            + "Could not look up 'AplFailed' right now. Try again later."),
                    "The source must be told the lookup failed, got " + output.messageTexts());
            helper.succeed();
        } finally {
            server.setUsesAuthentication(online);
            NameLookup.reset(server);
        }
    }

    /**
     * Vanilla cannot tell a failed request from an unknown name: {@code findProfileByName} answers
     * empty for both ({@code MinecraftServicesProfileRepository.findProfileByName} catches {@code
     * MinecraftClientException}), and {@code createUnknownProfile} then returns the offline id
     * ({@code CachedUserNameToIdResolver.java:68-74}). So on a server that does not authenticate,
     * {@code /op Steve} with Mojang unreachable opps the offline id, as vanilla does.
     */
    public static void aFailedLookupGetsTheOfflineIdOnAnOfflineServer(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final boolean online = server.usesAuthentication();
        server.setUsesAuthentication(false);
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "op AplUnreachable") == 1,
                    "The command must answer at once");
            helper.assertTrue(
                    opped(server, "aplunreachable"),
                    "An offline server must op the offline id when Mojang cannot be reached, ops="
                            + Arrays.toString(server.getPlayerList().getOpNames())
                            + " messages="
                            + output.messageTexts());
            helper.assertTrue(
                    server.services()
                            .nameToIdCache()
                            .get(UUIDUtil.createOfflinePlayerUUID("aplunreachable"))
                            .isPresent(),
                    "The offline id must be vanilla's, built from the lowercased name");
            helper.succeed();
        } finally {
            server.setUsesAuthentication(online);
            NameLookup.reset(server);
        }
    }

    /** The server's own share of Mojang's limit is spent: nothing is looked up or changed. */
    public static void aLookupRefusedByTheServerLimitChangesNothing(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.TOO_MANY, null),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            execute(helper, output, "op AplTooMany");
            helper.assertTrue(
                    !opped(server, "AplTooMany"),
                    "A refused lookup must not op anything, ops="
                            + Arrays.toString(server.getPlayerList().getOpNames()));
            helper.assertTrue(
                    output.messageTexts()
                            .contains(PREFIX + "Too many name lookups on this server right now."),
                    "The source must be told the server is busy, got " + output.messageTexts());
            helper.succeed();
        } finally {
            NameLookup.reset(server);
        }
    }

    /**
     * One source may start one lookup a second; the second is refused and never reaches the lookup.
     * The count of lookups started is the assertion that can fail: every test in this file shares
     * one server and runs in one batch, so the op list is not this test's to read.
     */
    public static void aSecondLookupInTheSameSecondIsRefused(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplLimited");
        final int[] started = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.FOUND, target),
                        // The answer is dropped, so nothing is applied while the test runs.
                        runnable -> started[0]++,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "op AplLimited") == 1,
                    "The first lookup must be accepted");
            output.clear();
            helper.assertTrue(
                    execute(helper, output, "op AplLimitedTwo") == 0,
                    "A second lookup in the same second must be refused");
            helper.assertTrue(
                    output.messageTexts().stream()
                            .anyMatch(
                                    text ->
                                            text.startsWith(
                                                    PREFIX + "You can look up another name in ")),
                    "The source must be told to wait, got " + output.messageTexts());
            helper.assertTrue(
                    started[0] == 1,
                    "A refused lookup must not reach the lookup, started=" + started[0]);
            helper.succeed();
        } finally {
            clearAllowance(server);
            NameLookup.reset(server);
        }
    }

    /**
     * A found name that arrives too late is not acted on: the name is cached and the source is
     * asked to run the command again, which then answers from the cache.
     *
     * <p>The GameTest server's resolver is not vanilla's, so a cache probe stands in for the entry
     * the stale answer wrote; the write itself is checked through the resolver's own {@code get}.
     */
    public static void aStaleAnswerIsNotActedOnAndTheRetryUsesTheCache(
            final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        clearAllowance(server);
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplLate");
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.STALE, target);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "op AplLate") == 1, "The command must answer at once");
            helper.assertTrue(!opped(server, "AplLate"), "A stale answer must not be acted on");
            helper.assertTrue(
                    output.messageTexts()
                            .contains(
                                    PREFIX
                                            + "Found 'AplLate', but the lookup took too long to act on."
                                            + " Run the command again."),
                    "The source must be told to run the command again, got "
                            + output.messageTexts());
            helper.assertTrue(
                    server.services().nameToIdCache().get(target.id()).isPresent(),
                    "A stale answer must cache the name, so the retry answers at once");
            output.clear();
            // The retry is a second lookup in the same second; this test is about STALE, not the
            // per-source limit, so the allowance starts clean again.
            clearAllowance(server);
            // The GameTest server's resolver is not vanilla's, so the cache probe stands in for
            // the entry the stale answer wrote.
            AsyncProfileHook.install(server, (ignored, name) -> Optional.of(target));
            helper.assertTrue(
                    execute(helper, output, "op AplLate") == 1, "The retry must be accepted");
            helper.assertTrue(opped(server, "AplLate"), "The retry must act on the cached name");
            helper.assertTrue(
                    lookups[0] == 1,
                    "The retry must not look the name up again, lookups=" + lookups[0]);
            helper.succeed();
        } finally {
            AsyncProfileHook.reset(server);
            clearAllowance(server);
            NameLookup.reset(server);
        }
    }

    /**
     * The freeze pin: a lookup that takes a second must not hold the server thread. A command that
     * waited for the answer would take at least that second; this one returns at once, with nothing
     * opped yet. The test then joins the lookup thread, so the answer has been handed to the server
     * before the next test starts and nothing is applied during a later one.
     */
    public static void aSlowLookupDoesNotHoldTheServerThread(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplSlow");
        final AtomicReference<Thread> worker = new AtomicReference<>();
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            try {
                                Thread.sleep(1000);
                            } catch (InterruptedException interrupted) {
                                Thread.currentThread().interrupt();
                            }
                            return new NameLookup.Answer(NameLookup.EnumStatus.FOUND, target);
                        },
                        // A real background thread, as in production: the answer arrives later.
                        runnable -> {
                            final Thread thread = new Thread(runnable, "AplSlowLookup");
                            thread.setDaemon(true);
                            worker.set(thread);
                            thread.start();
                        },
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            final long started = System.nanoTime();
            helper.assertTrue(
                    execute(helper, output, "op AplSlow") == 1,
                    "The command must answer at once, before the lookup has an answer");
            final long elapsedMillis = (System.nanoTime() - started) / 1_000_000;
            helper.assertTrue(
                    elapsedMillis < 500,
                    "The command must not wait for the lookup, took " + elapsedMillis + " ms");
            helper.assertTrue(
                    !opped(server, target.name()),
                    "Nothing may be granted before the answer arrives");
            // The GameTest server ticks as fast as it can, so a tick count is not a wall-clock
            // wait: join the lookup thread, then let the task it posted run on the next tick.
            worker.get().join(10_000);
            helper.runAfterDelay(
                    2,
                    () -> {
                        helper.assertTrue(
                                server.getPlayerList().isOp(target),
                                "The answer must be applied once it arrives");
                        helper.succeed();
                    });
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for the lookup", interrupted);
        } finally {
            NameLookup.reset(server);
        }
    }

    /**
     * A name the server has not cached is looked up off the server thread: the command answers at
     * once, the tick loop keeps running, and vanilla's own {@code opPlayers} applies the answer.
     */
    public static void anUncachedNameIsOppedOnceTheLookupAnswers(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplGhost");
        final AtomicReference<Runnable> pending = new AtomicReference<>();
        NameLookup.install(server, stub(server, target, pending));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "op AplGhost") == 1,
                    "The command must answer at once, before the lookup has an answer");
            helper.assertTrue(
                    output.messageTexts().contains(PREFIX + "Looking up AplGhost..."),
                    "The source must be told the lookup is running, got " + output.messageTexts());
            helper.assertTrue(
                    !opped(server, target.name()),
                    "Nothing may be granted before the answer arrives");
            // This step runs only if the server ticked 5 times while the answer was held: a
            // command that waited for the answer would never have returned.
            helper.runAfterDelay(
                    5,
                    () -> {
                        helper.assertTrue(
                                !opped(server, target.name()),
                                "Nothing may be granted before the answer arrives");
                        pending.get().run();
                        helper.runAfterDelay(
                                2,
                                () -> {
                                    helper.assertTrue(
                                            server.getPlayerList().isOp(target),
                                            "The answer must be applied once it arrives");
                                    helper.assertTrue(
                                            output.messageTexts()
                                                    .contains(
                                                            Component.translatable(
                                                                            "commands.op.success",
                                                                            target.name())
                                                                    .getString()),
                                            "Vanilla's own success message must be sent, got "
                                                    + output.messageTexts());
                                    helper.assertTrue(
                                            server.services()
                                                    .nameToIdCache()
                                                    .get(target.id())
                                                    .isPresent(),
                                            "A found answer must cache the name, so the next"
                                                    + " command answers without a lookup");
                                    NameLookup.reset(server);
                                    helper.succeed();
                                });
                    });
        } finally {
            NameLookup.reset(server);
        }
    }

    /**
     * A name the cache already holds takes vanilla's path: the command applies it before it
     * returns, sends no "Looking up" line, and never asks the lookup.
     */
    public static void aKnownNameIsOppedWithoutALookup(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplKnown");
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        AsyncProfileHook.install(server, (ignored, name) -> Optional.of(target));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "op AplKnown") == 1,
                    "A cached name must be applied by the command itself");
            helper.assertTrue(
                    server.getPlayerList().isOp(target),
                    "A cached name must be applied before the command returns");
            helper.assertTrue(
                    output.messageTexts()
                            .equals(
                                    List.of(
                                            Component.translatable(
                                                            "commands.op.success", target.name())
                                                    .getString())),
                    "A cached name must send only vanilla's success message, got "
                            + output.messageTexts());
            helper.assertTrue(lookups[0] == 0, "A cached name must not be looked up");
            output.clear();
            // Vanilla's own failure for a second /op, unchanged: the dispatcher throws it.
            final CommandSyntaxException alreadyOp = failure(helper, output, "op AplKnown");
            helper.assertTrue(
                    alreadyOp
                            .getRawMessage()
                            .getString()
                            .equals(Component.translatable("commands.op.failed").getString()),
                    "Vanilla's own failure must be thrown, got " + alreadyOp.getRawMessage());
            helper.assertTrue(
                    output.messageTexts().isEmpty(),
                    "A failed /op must send nothing, got " + output.messageTexts());
            helper.succeed();
        } finally {
            AsyncProfileHook.reset(server);
            NameLookup.reset(server);
        }
    }

    /**
     * A name Mojang does not know changes nothing and says so. The name check ignores case, so it
     * fails if the offline branch runs on an authenticating server: that branch writes the
     * lowercased name.
     */
    public static void aNameMojangDoesNotKnowIsNotOpped(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.NOT_FOUND, null),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        // An authenticating server refuses the name; an offline one acts on the offline id.
        final boolean online = server.usesAuthentication();
        server.setUsesAuthentication(true);
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            execute(helper, output, "op AplNobody");
            helper.assertTrue(
                    !opped(server, "AplNobody"),
                    "A name Mojang does not know must not be opped, ops="
                            + Arrays.toString(server.getPlayerList().getOpNames()));
            helper.assertTrue(
                    output.messageTexts()
                            .contains(PREFIX + "Mojang has no player named 'AplNobody'."),
                    "The source must be told the name is unknown, got " + output.messageTexts());
            helper.succeed();
        } finally {
            server.setUsesAuthentication(online);
            NameLookup.reset(server);
        }
    }

    /** {@code /deop} takes the same path, and vanilla's own {@code deopPlayers} applies it. */
    public static void anUncachedNameIsDeoppedOnceTheLookupAnswers(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplGhostOp");
        server.getPlayerList().op(target);
        final AtomicReference<Runnable> pending = new AtomicReference<>();
        NameLookup.install(server, stub(server, target, pending));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "deop AplGhostOp") == 1,
                    "The command must answer at once, before the lookup has an answer");
            helper.assertTrue(
                    output.messageTexts().contains(PREFIX + "Looking up AplGhostOp..."),
                    "The source must be told the lookup is running, got " + output.messageTexts());
            helper.assertTrue(
                    server.getPlayerList().isOp(target),
                    "Nothing may be revoked before the answer arrives");
            // This step runs only if the server ticked 5 times while the answer was held: a
            // command that waited for the answer would never have returned.
            helper.runAfterDelay(
                    5,
                    () -> {
                        pending.get().run();
                        helper.runAfterDelay(
                                2,
                                () -> {
                                    helper.assertTrue(
                                            !server.getPlayerList().isOp(target),
                                            "The answer must be applied once it arrives");
                                    helper.assertTrue(
                                            output.messageTexts()
                                                    .contains(
                                                            Component.translatable(
                                                                            "commands.deop.success",
                                                                            target.name())
                                                                    .getString()),
                                            "Vanilla's own success message must be sent, got "
                                                    + output.messageTexts());
                                    NameLookup.reset(server);
                                    helper.succeed();
                                });
                    });
        } finally {
            NameLookup.reset(server);
        }
    }

    /** A cached name is deopped by the command itself, with vanilla's message and no lookup. */
    public static void aKnownNameIsDeoppedWithoutALookup(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplKnownOp");
        server.getPlayerList().op(target);
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        AsyncProfileHook.install(server, (ignored, name) -> Optional.of(target));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "deop AplKnownOp") == 1,
                    "A cached name must be applied by the command itself");
            helper.assertTrue(
                    !server.getPlayerList().isOp(target),
                    "A cached name must be applied before the command returns");
            helper.assertTrue(
                    output.messageTexts()
                            .equals(
                                    List.of(
                                            Component.translatable(
                                                            "commands.deop.success", target.name())
                                                    .getString())),
                    "A cached name must send only vanilla's success message, got "
                            + output.messageTexts());
            helper.assertTrue(lookups[0] == 0, "A cached name must not be looked up");
            helper.succeed();
        } finally {
            AsyncProfileHook.reset(server);
            NameLookup.reset(server);
        }
    }

    /**
     * A name the server has not cached is banned once the answer arrives. Vanilla's own {@code
     * banPlayers} writes the entry with the reason the command was given.
     */
    public static void anUncachedNameIsBannedOnceTheLookupAnswers(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplBanned");
        final AtomicReference<Runnable> pending = new AtomicReference<>();
        NameLookup.install(server, stub(server, target, pending));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "ban AplBanned griefing") == 1,
                    "The command must answer at once, before the lookup has an answer");
            helper.assertTrue(
                    output.messageTexts().contains(PREFIX + "Looking up AplBanned..."),
                    "The source must be told the lookup is running, got " + output.messageTexts());
            helper.assertTrue(
                    !banned(server, target.name()),
                    "Nothing may be banned before the answer arrives");
            // This step runs only if the server ticked 5 times while the answer was held: a
            // command that waited for the answer would never have returned.
            helper.runAfterDelay(
                    5,
                    () -> {
                        pending.get().run();
                        helper.runAfterDelay(
                                2,
                                () -> {
                                    helper.assertTrue(
                                            server.getPlayerList().getBans().isBanned(target),
                                            "The answer must be applied once it arrives");
                                    helper.assertTrue(
                                            output.messageTexts()
                                                    .contains(
                                                            Component.translatable(
                                                                            "commands.ban.success",
                                                                            Component.literal(
                                                                                    "AplBanned"),
                                                                            Component.literal(
                                                                                    "griefing"))
                                                                    .getString()),
                                            "Vanilla's own success message must be sent, got "
                                                    + output.messageTexts());
                                    helper.assertTrue(
                                            Arrays.asList(
                                                            server.getPlayerList()
                                                                    .getBans()
                                                                    .getUserList())
                                                    .contains("AplBanned"),
                                            "The ban list must hold the name");
                                    NameLookup.reset(server);
                                    helper.succeed();
                                });
                    });
        } finally {
            NameLookup.reset(server);
        }
    }

    /** A cached name is banned by the command itself, with vanilla's message and no lookup. */
    public static void aKnownNameIsBannedWithoutALookup(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplKnownBan");
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        AsyncProfileHook.install(server, (ignored, name) -> Optional.of(target));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "ban AplKnownBan") == 1,
                    "A cached name must be applied by the command itself");
            helper.assertTrue(
                    server.getPlayerList().getBans().isBanned(target),
                    "A cached name must be banned before the command returns");
            helper.assertTrue(
                    output.messageTexts()
                            .equals(
                                    List.of(
                                            Component.translatable(
                                                            "commands.ban.success",
                                                            Component.literal(target.name()),
                                                            Component.translatable(
                                                                    "multiplayer.disconnect.banned"
                                                                            + ".reason.default"))
                                                    .getString())),
                    "A cached name must send only vanilla's success message, got "
                            + output.messageTexts());
            helper.assertTrue(lookups[0] == 0, "A cached name must not be looked up");
            helper.succeed();
        } finally {
            AsyncProfileHook.reset(server);
            NameLookup.reset(server);
        }
    }

    /**
     * A name Mojang does not know is not banned, and the source is told why. The name check ignores
     * case, so it fails if the offline branch runs on an authenticating server.
     */
    public static void aNameMojangDoesNotKnowIsNotBanned(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.NOT_FOUND, null),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        // An authenticating server refuses the name; an offline one acts on the offline id.
        final boolean online = server.usesAuthentication();
        server.setUsesAuthentication(true);
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            execute(helper, output, "ban AplNobodyBan");
            helper.assertTrue(
                    !banned(server, "AplNobodyBan"),
                    "A name Mojang does not know must not be banned, bans="
                            + Arrays.toString(server.getPlayerList().getBans().getUserList()));
            helper.assertTrue(
                    output.messageTexts()
                            .contains(PREFIX + "Mojang has no player named 'AplNobodyBan'."),
                    "The source must be told the name is unknown, got " + output.messageTexts());
            helper.succeed();
        } finally {
            server.setUsesAuthentication(online);
            NameLookup.reset(server);
        }
    }

    /** {@code /pardon} takes the same path, and vanilla's own {@code pardonPlayers} applies it. */
    public static void anUncachedNameIsPardonedOnceTheLookupAnswers(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplPardoned");
        server.getPlayerList().getBans().add(new UserBanListEntry(target));
        final AtomicReference<Runnable> pending = new AtomicReference<>();
        NameLookup.install(server, stub(server, target, pending));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "pardon AplPardoned") == 1,
                    "The command must answer at once, before the lookup has an answer");
            helper.assertTrue(
                    output.messageTexts().contains(PREFIX + "Looking up AplPardoned..."),
                    "The source must be told the lookup is running, got " + output.messageTexts());
            helper.assertTrue(
                    banned(server, target.name()),
                    "Nothing may be pardoned before the answer arrives");
            // This step runs only if the server ticked 5 times while the answer was held: a
            // command that waited for the answer would never have returned.
            helper.runAfterDelay(
                    5,
                    () -> {
                        pending.get().run();
                        helper.runAfterDelay(
                                2,
                                () -> {
                                    helper.assertTrue(
                                            !server.getPlayerList().getBans().isBanned(target),
                                            "The answer must be applied once it arrives");
                                    helper.assertTrue(
                                            output.messageTexts()
                                                    .contains(
                                                            Component.translatable(
                                                                            "commands.pardon"
                                                                                    + ".success",
                                                                            Component.literal(
                                                                                    target.name()))
                                                                    .getString()),
                                            "Vanilla's own success message must be sent, got "
                                                    + output.messageTexts());
                                    NameLookup.reset(server);
                                    helper.succeed();
                                });
                    });
        } finally {
            NameLookup.reset(server);
        }
    }

    /** A cached name is pardoned by the command itself, with vanilla's message and no lookup. */
    public static void aKnownNameIsPardonedWithoutALookup(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplKnownPardon");
        server.getPlayerList().getBans().add(new UserBanListEntry(target));
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        AsyncProfileHook.install(server, (ignored, name) -> Optional.of(target));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "pardon AplKnownPardon") == 1,
                    "A cached name must be applied by the command itself");
            helper.assertTrue(
                    !server.getPlayerList().getBans().isBanned(target),
                    "A cached name must be pardoned before the command returns");
            helper.assertTrue(
                    output.messageTexts()
                            .equals(
                                    List.of(
                                            Component.translatable(
                                                            "commands.pardon.success",
                                                            Component.literal(target.name()))
                                                    .getString())),
                    "A cached name must send only vanilla's success message, got "
                            + output.messageTexts());
            helper.assertTrue(lookups[0] == 0, "A cached name must not be looked up");
            helper.succeed();
        } finally {
            AsyncProfileHook.reset(server);
            NameLookup.reset(server);
        }
    }

    /**
     * A name the server has not cached is whitelisted once the answer arrives. Vanilla's own {@code
     * addPlayers} writes the entry.
     */
    public static void anUncachedNameIsWhitelistedOnceTheLookupAnswers(
            final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplListed");
        final AtomicReference<Runnable> pending = new AtomicReference<>();
        NameLookup.install(server, stub(server, target, pending));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "whitelist add AplListed") == 1,
                    "The command must answer at once, before the lookup has an answer");
            helper.assertTrue(
                    output.messageTexts().contains(PREFIX + "Looking up AplListed..."),
                    "The source must be told the lookup is running, got " + output.messageTexts());
            helper.assertTrue(
                    !whitelisted(server, target.name()),
                    "Nothing may be whitelisted before the answer arrives");
            // This step runs only if the server ticked 5 times while the answer was held: a
            // command that waited for the answer would never have returned.
            helper.runAfterDelay(
                    5,
                    () -> {
                        pending.get().run();
                        helper.runAfterDelay(
                                2,
                                () -> {
                                    helper.assertTrue(
                                            server.getPlayerList()
                                                    .getWhiteList()
                                                    .isWhiteListed(target),
                                            "The answer must be applied once it arrives");
                                    helper.assertTrue(
                                            output.messageTexts()
                                                    .contains(
                                                            Component.translatable(
                                                                            "commands.whitelist"
                                                                                    + ".add"
                                                                                    + ".success",
                                                                            Component.literal(
                                                                                    target.name()))
                                                                    .getString()),
                                            "Vanilla's own success message must be sent, got "
                                                    + output.messageTexts());
                                    helper.assertTrue(
                                            Arrays.asList(
                                                            server.getPlayerList()
                                                                    .getWhiteListNames())
                                                    .contains("AplListed"),
                                            "The whitelist must hold the name");
                                    NameLookup.reset(server);
                                    helper.succeed();
                                });
                    });
        } finally {
            NameLookup.reset(server);
        }
    }

    /** A cached name is whitelisted by the command itself, with vanilla's message and no lookup. */
    public static void aKnownNameIsWhitelistedWithoutALookup(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplKnownListed");
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        AsyncProfileHook.install(server, (ignored, name) -> Optional.of(target));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "whitelist add AplKnownListed") == 1,
                    "A cached name must be applied by the command itself");
            helper.assertTrue(
                    server.getPlayerList().getWhiteList().isWhiteListed(target),
                    "A cached name must be whitelisted before the command returns");
            helper.assertTrue(
                    output.messageTexts()
                            .equals(
                                    List.of(
                                            Component.translatable(
                                                            "commands.whitelist.add.success",
                                                            Component.literal(target.name()))
                                                    .getString())),
                    "A cached name must send only vanilla's success message, got "
                            + output.messageTexts());
            helper.assertTrue(lookups[0] == 0, "A cached name must not be looked up");
            helper.succeed();
        } finally {
            AsyncProfileHook.reset(server);
            NameLookup.reset(server);
        }
    }

    /**
     * A name Mojang does not know is not whitelisted, and the source is told why. The name check
     * ignores case, so it fails if the offline branch runs on an authenticating server.
     */
    public static void aNameMojangDoesNotKnowIsNotWhitelisted(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.NOT_FOUND, null),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        // An authenticating server refuses the name; an offline one acts on the offline id.
        final boolean online = server.usesAuthentication();
        server.setUsesAuthentication(true);
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            execute(helper, output, "whitelist add AplNobodyListed");
            helper.assertTrue(
                    !whitelisted(server, "AplNobodyListed"),
                    "A name Mojang does not know must not be whitelisted, list="
                            + Arrays.toString(server.getPlayerList().getWhiteListNames()));
            helper.assertTrue(
                    output.messageTexts()
                            .contains(PREFIX + "Mojang has no player named 'AplNobodyListed'."),
                    "The source must be told the name is unknown, got " + output.messageTexts());
            helper.succeed();
        } finally {
            server.setUsesAuthentication(online);
            NameLookup.reset(server);
        }
    }

    /**
     * {@code /whitelist remove} takes the same path, and vanilla's own {@code removePlayers}
     * applies it.
     */
    public static void anUncachedNameIsUnlistedOnceTheLookupAnswers(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplUnlisted");
        server.getPlayerList().getWhiteList().add(new UserWhiteListEntry(target));
        final AtomicReference<Runnable> pending = new AtomicReference<>();
        NameLookup.install(server, stub(server, target, pending));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "whitelist remove AplUnlisted") == 1,
                    "The command must answer at once, before the lookup has an answer");
            helper.assertTrue(
                    output.messageTexts().contains(PREFIX + "Looking up AplUnlisted..."),
                    "The source must be told the lookup is running, got " + output.messageTexts());
            helper.assertTrue(
                    whitelisted(server, target.name()),
                    "Nothing may be removed before the answer arrives");
            // This step runs only if the server ticked 5 times while the answer was held: a
            // command that waited for the answer would never have returned.
            helper.runAfterDelay(
                    5,
                    () -> {
                        pending.get().run();
                        helper.runAfterDelay(
                                2,
                                () -> {
                                    helper.assertTrue(
                                            !server.getPlayerList()
                                                    .getWhiteList()
                                                    .isWhiteListed(target),
                                            "The answer must be applied once it arrives");
                                    helper.assertTrue(
                                            output.messageTexts()
                                                    .contains(
                                                            Component.translatable(
                                                                            "commands.whitelist"
                                                                                    + ".remove"
                                                                                    + ".success",
                                                                            Component.literal(
                                                                                    target.name()))
                                                                    .getString()),
                                            "Vanilla's own success message must be sent, got "
                                                    + output.messageTexts());
                                    NameLookup.reset(server);
                                    helper.succeed();
                                });
                    });
        } finally {
            NameLookup.reset(server);
        }
    }

    /** A cached name is removed by the command itself, with vanilla's message and no lookup. */
    public static void aKnownNameIsUnlistedWithoutALookup(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplKnownUnlisted");
        server.getPlayerList().getWhiteList().add(new UserWhiteListEntry(target));
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        AsyncProfileHook.install(server, (ignored, name) -> Optional.of(target));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            helper.assertTrue(
                    execute(helper, output, "whitelist remove AplKnownUnlisted") == 1,
                    "A cached name must be applied by the command itself");
            helper.assertTrue(
                    !server.getPlayerList().getWhiteList().isWhiteListed(target),
                    "A cached name must be removed before the command returns");
            helper.assertTrue(
                    output.messageTexts()
                            .equals(
                                    List.of(
                                            Component.translatable(
                                                            "commands.whitelist.remove.success",
                                                            Component.literal(target.name()))
                                                    .getString())),
                    "A cached name must send only vanilla's success message, got "
                            + output.messageTexts());
            helper.assertTrue(lookups[0] == 0, "A cached name must not be looked up");
            helper.succeed();
        } finally {
            AsyncProfileHook.reset(server);
            NameLookup.reset(server);
        }
    }

    /**
     * The real path a player's command takes: {@code performPrefixedCommand} parses, builds the
     * execution context and runs the command, where {@code dispatcher.execute} skips that. The
     * answer is applied before the call returns, because the stub's worker runs inline.
     */
    public static void aCommandRunThroughTheServerAppliesTheAnswer(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final NameAndId target = new NameAndId(UUID.randomUUID(), "AplPerformed");
        NameLookup.install(
                server,
                new NameLookup(
                        name -> new NameLookup.Answer(NameLookup.EnumStatus.FOUND, target),
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            server.getCommands().performPrefixedCommand(output.source(server), "op AplPerformed");
            helper.assertTrue(
                    server.getPlayerList().isOp(target),
                    "The answer must be applied through the server's own command path, ops="
                            + Arrays.toString(server.getPlayerList().getOpNames()));
            helper.assertTrue(
                    output.messageTexts()
                            .contains(
                                    Component.translatable("commands.op.success", target.name())
                                            .getString()),
                    "Vanilla's own success message must be sent, got " + output.messageTexts());
            helper.succeed();
        } finally {
            NameLookup.reset(server);
        }
    }

    /**
     * A selector is vanilla's: it reads online players only ({@code
     * GameProfileArgument.SelectorResult.getNames}) and never reaches the lookup, so with nobody
     * online it fails with vanilla's own message.
     */
    public static void aSelectorNeverReachesTheLookup(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        try {
            final CommandSyntaxException noPlayers = failure(helper, output, "op @a");
            helper.assertTrue(
                    noPlayers
                            .getRawMessage()
                            .getString()
                            .equals(
                                    Component.translatable("argument.entity.notfound.player")
                                            .getString()),
                    "A selector with nobody online must fail with vanilla's message, got "
                            + noPlayers.getRawMessage());
            helper.assertTrue(
                    lookups[0] == 0, "A selector must not reach the lookup, lookups=" + lookups[0]);
            helper.succeed();
        } finally {
            NameLookup.reset(server);
        }
    }

    /**
     * A name that cannot belong to an account is answered without asking Mojang, as vanilla does:
     * {@code lookupGameProfile} returns {@code createUnknownProfile} for it ({@code
     * CachedUserNameToIdResolver.java:68-70}), so an authenticating server throws {@code
     * argument.player.unknown} and an offline one gets the offline id. Neither spends the
     * per-source allowance, because no lookup is made.
     */
    public static void aNameThatCannotBeAnAccountIsAnsweredAsVanillaDoes(
            final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final int[] lookups = {0};
        NameLookup.install(
                server,
                new NameLookup(
                        name -> {
                            lookups[0]++;
                            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
                        },
                        Runnable::run,
                        server::execute,
                        server::isSameThread,
                        AsyncProfileLookups.LOGGER));
        final boolean online = server.usesAuthentication();
        final CapturedCommandOutput output = new CapturedCommandOutput();
        clearAllowance(server);
        // 17 characters: longer than any account name (StringUtil.isValidPlayerName).
        final String tooLong = "AplSeventeenChars";
        try {
            server.setUsesAuthentication(true);
            final CommandSyntaxException unknown = failure(helper, output, "op " + tooLong);
            helper.assertTrue(
                    unknown.getRawMessage()
                            .getString()
                            .equals(Component.translatable("argument.player.unknown").getString()),
                    "An online server must throw vanilla's unknown-player error, got "
                            + unknown.getRawMessage());
            helper.assertTrue(
                    lookups[0] == 0,
                    "A name that cannot be an account must not be looked up, lookups="
                            + lookups[0]);
            // The allowance is untouched, so a real lookup still goes through.
            helper.assertTrue(
                    execute(helper, output, "op AplAfterInvalid") == 1,
                    "An invalid name must not spend the per-source allowance");
            server.setUsesAuthentication(false);
            output.clear();
            helper.assertTrue(
                    execute(helper, output, "op " + tooLong) == 1,
                    "An offline server must answer at once");
            helper.assertTrue(
                    opped(server, tooLong.toLowerCase(Locale.ROOT)),
                    "An offline server must op the offline id, ops="
                            + Arrays.toString(server.getPlayerList().getOpNames()));
            helper.succeed();
        } finally {
            server.setUsesAuthentication(online);
            NameLookup.reset(server);
        }
    }

    /**
     * The name cache a dedicated server has, read from a real usercache.json: a name that is still
     * valid is answered without a request and counts as used, and an expired or missing one is not
     * answered.
     */
    public static void theServersOwnCacheAnswersOnlyValidNames(final GameTestHelper helper) {
        final NameAndId valid = new NameAndId(UUID.randomUUID(), "AplValid");
        final NameAndId expired = new NameAndId(UUID.randomUUID(), "AplExpired");
        final CacheFile fixture = cacheOf(valid, expired);
        final CachedUserNameToIdResolver cache = fixture.cache();
        try {
            final long before = cache.profilesByName.get("aplvalid").lastAccess();
            helper.assertTrue(
                    AsyncProfileHook.cached(cache, "APLVALID").equals(Optional.of(valid)),
                    "A valid name must be answered from the cache, whatever its case");
            helper.assertTrue(
                    cache.profilesByName.get("aplvalid").lastAccess() > before,
                    "Reading a name must count as using it");
            final NameAndId renamed = new NameAndId(expired.id(), "AplRenamed");
            cache.add(renamed);
            helper.assertTrue(
                    AsyncProfileHook.cached(cache, "AplExpired").isEmpty(),
                    "An expired name must not be answered from the cache");
            helper.assertTrue(
                    cache.get(renamed.id()).equals(Optional.of(renamed)),
                    "Dropping an old name must preserve the current name under its UUID");
            helper.assertTrue(
                    AsyncProfileHook.cached(cache, "AplMissing").isEmpty(),
                    "A missing name must not be answered from the cache");
            helper.succeed();
        } finally {
            fixture.delete();
        }
    }

    /**
     * Vanilla's {@code get(String)} drops an expired entry from both of its maps and saves the
     * updated cache ({@code CachedUserNameToIdResolver.java:106-131}), so the stale UUID cannot
     * answer a lookup by id and the expired name does not stay in usercache.json. The cache peek
     * must do the same without asking Mojang.
     */
    public static void theServersOwnCacheDropsAnExpiredNameLikeVanilla(
            final GameTestHelper helper) {
        final NameAndId valid = new NameAndId(UUID.randomUUID(), "AplStillValid");
        final NameAndId expired = new NameAndId(UUID.randomUUID(), "AplWasExpired");
        final CacheFile fixture = cacheOf(valid, expired);
        final CachedUserNameToIdResolver cache = fixture.cache();
        try {
            helper.assertTrue(
                    cache.get(expired.id()).isPresent(),
                    "The fixture must load the expired entry, as vanilla's cache load does");
            helper.assertTrue(
                    AsyncProfileHook.cached(cache, "AplWasExpired").isEmpty(),
                    "An expired name must not be answered from the cache");
            helper.assertTrue(
                    cache.get(expired.id()).isEmpty(),
                    "An expired entry must be dropped like vanilla's get(String)");
            helper.assertTrue(
                    !Files.readString(fixture.file()).contains("AplWasExpired"),
                    "The saved cache must not keep the expired name");
            helper.assertTrue(
                    AsyncProfileHook.cached(cache, "AplStillValid").equals(Optional.of(valid)),
                    "A valid name must still be answered after an expired one is dropped");
            helper.succeed();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            fixture.delete();
        }
    }

    /** A vanilla cache that can't ask Mojang, loaded from a file of its own. */
    private static CacheFile cacheOf(final NameAndId valid, final NameAndId expired) {
        try {
            final Path file = Files.createTempFile("usercache", ".json");
            Files.writeString(
                    file,
                    "[" + entry(valid, "2999-01-01") + "," + entry(expired, "2001-01-01") + "]");
            return new CacheFile(
                    new CachedUserNameToIdResolver(new RefusingRepository(), file.toFile()), file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private record CacheFile(CachedUserNameToIdResolver cache, Path file) {
        private void delete() {
            try {
                Files.deleteIfExists(this.file);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }
    }

    private static String entry(final NameAndId player, final String expiryDay) {
        return """
                {"uuid": "%s", "name": "%s", "expiresOn": "%s 00:00:00 +0000"}"""
                .formatted(player.id(), player.name(), expiryDay);
    }

    private static final class RefusingRepository implements GameProfileRepository {
        @Override
        public void findProfilesByNames(
                final String[] names, final ProfileLookupCallback callback) {
            throw new AssertionError("The cache must not ask for " + Arrays.toString(names));
        }

        @Override
        public Optional<com.mojang.authlib.services.response.NameAndId> findProfileByName(
                final String name) {
            throw new AssertionError("The cache must not ask for " + name);
        }
    }

    /** The console source shares one allowance across tests, so each test clears it. */
    private static void clearAllowance(final MinecraftServer server) {
        CommandRateLimit.clearAll(server);
    }

    /**
     * The three lists are keyed by UUID ({@code UserWhiteList.getKeyForUser}, {@code
     * UserBanList.getKeyForUser}, {@code ServerOpList.getKeyForUser}), so a fresh UUID is never in
     * them and only a name can say whether a command changed anything. The comparison ignores case
     * because the offline branch writes the lowercased name ({@code AsyncProfileHook.apply}), so a
     * case-sensitive check would pass whether or not that branch ran.
     */
    private static boolean opped(final MinecraftServer server, final String name) {
        return listed(server.getPlayerList().getOpNames(), name);
    }

    private static boolean banned(final MinecraftServer server, final String name) {
        return listed(server.getPlayerList().getBans().getUserList(), name);
    }

    private static boolean whitelisted(final MinecraftServer server, final String name) {
        return listed(server.getPlayerList().getWhiteListNames(), name);
    }

    private static boolean listed(final String[] names, final String name) {
        for (String listed : names) {
            if (listed.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * A lookup whose answer the test holds: the worker is {@code pending::set}, so the command
     * returns while the answer is still outstanding.
     */
    private static NameLookup stub(
            final MinecraftServer server,
            final NameAndId target,
            final AtomicReference<Runnable> pending) {
        return new NameLookup(
                name -> new NameLookup.Answer(NameLookup.EnumStatus.FOUND, target),
                pending::set,
                server::execute,
                server::isSameThread,
                AsyncProfileLookups.LOGGER);
    }

    private static int execute(
            final GameTestHelper helper, final CapturedCommandOutput output, final String command) {
        final MinecraftServer server = helper.getLevel().getServer();
        try {
            return CommandAnswers.execute(output.source(server), command);
        } catch (CommandSyntaxException exception) {
            throw new IllegalStateException("Could not execute /" + command, exception);
        }
    }

    /** Runs {@code command} and returns the syntax exception vanilla's own body threw. */
    private static CommandSyntaxException failure(
            final GameTestHelper helper, final CapturedCommandOutput output, final String command) {
        final MinecraftServer server = helper.getLevel().getServer();
        try {
            CommandAnswers.execute(output.source(server), command);
        } catch (CommandSyntaxException exception) {
            return exception;
        }
        throw new AssertionError("Expected /" + command + " to fail");
    }
}
