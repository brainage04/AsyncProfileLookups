package io.github.brainage04.asyncprofilelookups.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.asyncprofilelookups.AsyncProfileLookups;
import io.github.brainage04.brainagelib.command.CachedPlayerArgument;
import io.github.brainage04.brainagelib.lookup.CommandRateLimit;
import io.github.brainage04.brainagelib.lookup.NameLookup;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.CachedUserNameToIdResolver;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserNameToIdResolver;
import net.minecraft.util.StringUtil;

/**
 * Replaces the {@code executes} of a vanilla command's {@code targets} node, so a name the server
 * has not cached is looked up off the server thread and the command finishes when the answer
 * arrives.
 *
 * <p>Only the node's command changes. Brigadier's {@code CommandNode.addChild} sets an incoming
 * node's command onto the node already registered under that name and merges its children, so
 * registering the same literal and argument names again keeps vanilla's argument type, suggestions
 * and {@code requires}, and the command tree the client receives is unchanged.
 */
public final class AsyncProfileHook {
    /** Vanilla's own action body, called once the players are known. */
    @FunctionalInterface
    public interface IAction {
        int run(CommandSourceStack source, Collection<NameAndId> players)
                throws CommandSyntaxException;
    }

    /**
     * Answers the name the server's cache already holds, without asking Mojang. A test installs one
     * because the GameTest server's own resolver invents an offline id for every name.
     */
    @FunctionalInterface
    public interface ICacheProbe {
        Optional<NameAndId> cached(MinecraftServer server, String name);
    }

    private static final Map<MinecraftServer, ICacheProbe> PROBES = new WeakHashMap<>();

    /** Console, RCON and command blocks have no UUID, so they share one allowance. */
    private static final UUID NO_PLAYER = new UUID(0L, 0L);

    private AsyncProfileHook() {}

    public static int execute(
            final CommandContext<CommandSourceStack> context,
            final String argument,
            final IAction action)
            throws CommandSyntaxException {
        final CommandSourceStack source = context.getSource();
        final GameProfileArgument.Result players =
                context.getArgument(argument, GameProfileArgument.Result.class);
        // A selector reads online players only, so it never asks Mojang.
        if (players instanceof GameProfileArgument.SelectorResult) {
            return action.run(source, players.getNames(source));
        }
        final String typed = CachedPlayerArgument.typed(context, argument);
        final Optional<NameAndId> cached = cached(source.getServer(), typed);
        if (cached.isPresent()) {
            return action.run(source, List.of(cached.get()));
        }
        final MinecraftServer server = source.getServer();
        if (!StringUtil.isValidPlayerName(typed)) {
            // Vanilla answers a name that cannot belong to an account without asking Mojang:
            // lookupGameProfile returns createUnknownProfile(name) for it
            // (CachedUserNameToIdResolver.java:68-70), which is the offline id on a server that
            // does not authenticate and empty otherwise, where GameProfileArgument's lambda throws
            // ERROR_UNKNOWN_PLAYER (:64-66).
            if (server.usesAuthentication()) {
                throw GameProfileArgument.ERROR_UNKNOWN_PLAYER.create();
            }
            final NameAndId offline = NameAndId.createOffline(typed.toLowerCase(Locale.ROOT));
            server.services().nameToIdCache().add(offline);
            return action.run(source, List.of(offline));
        }
        final long wait =
                CommandRateLimit.of(server, "asyncprofilelookups lookup").refuse(key(source));
        if (wait != 0) {
            return AsyncProfileLookups.FEEDBACK.failure(
                    source, "You can look up another name in %s.", CommandRateLimit.describe(wait));
        }
        AsyncProfileLookups.FEEDBACK.neutral(source, "Looking up %s...", typed);
        NameLookup.of(server, "AsyncProfileLookups name lookup", AsyncProfileLookups.LOGGER)
                .lookup(typed, answer -> apply(source, typed, answer, action));
        return 1;
    }

    private static void apply(
            final CommandSourceStack source,
            final String typed,
            final NameLookup.Answer answer,
            final IAction action) {
        switch (answer.status()) {
            case FOUND -> {
                // add() also rewrites usercache.json, so the next command answers from the cache.
                source.getServer().services().nameToIdCache().add(answer.profile());
                run(source, action, List.of(answer.profile()));
            }
            case STALE -> {
                source.getServer().services().nameToIdCache().add(answer.profile());
                AsyncProfileLookups.FEEDBACK.failure(
                        source,
                        "Found '%s', but the lookup took too long to act on. Run the command again.",
                        typed);
            }
            case NOT_FOUND, FAILED -> {
                final MinecraftServer server = source.getServer();
                if (server.usesAuthentication()) {
                    AsyncProfileLookups.FEEDBACK.failure(
                            source,
                            answer.status() == NameLookup.EnumStatus.FAILED
                                    ? "Could not look up '%s' right now. Try again later."
                                    : "Mojang has no player named '%s'.",
                            typed);
                    return;
                }
                // Vanilla cannot tell a name Mojang does not know from a request that failed:
                // findProfileByName answers empty for both (MinecraftServicesProfileRepository
                // catches MinecraftClientException), and createUnknownProfile then returns the
                // offline id (CachedUserNameToIdResolver.java:68-74, set from !usesAuthentication()
                // at DedicatedServer.java:243). This mod's lookup does tell them apart
                // (NameLookup.find maps ProfileNotFoundException to NOT_FOUND and anything else to
                // FAILED), and folds both into vanilla's answer on purpose, so an offline server
                // behaves as vanilla's does. The id is built from the lowercased name (:103, :118),
                // which its hash is sensitive to (UUIDUtil.java:87).
                final NameAndId offline = NameAndId.createOffline(typed.toLowerCase(Locale.ROOT));
                server.services().nameToIdCache().add(offline);
                run(source, action, List.of(offline));
            }
            case TOO_MANY ->
                    AsyncProfileLookups.FEEDBACK.failure(
                            source, "Too many name lookups on this server right now.");
        }
    }

    /** The player's own allowance, or the one console, RCON and command blocks share. */
    private static UUID key(final CommandSourceStack source) {
        return source.getPlayer() == null ? NO_PLAYER : source.getPlayer().getUUID();
    }

    private static void run(
            final CommandSourceStack source,
            final IAction action,
            final Collection<NameAndId> players) {
        try {
            action.run(source, players);
        } catch (CommandSyntaxException e) {
            // The command already returned, so vanilla's own failure message is sent here instead.
            source.handleError(e, false, null);
        }
    }

    static Optional<NameAndId> cached(final MinecraftServer server, final String name) {
        final ICacheProbe probe;
        synchronized (PROBES) {
            probe = PROBES.get(server);
        }
        if (probe != null) {
            return probe.cached(server, name);
        }
        return cached(server.services().nameToIdCache(), name);
    }

    /**
     * The cached entry for {@code name}, read without {@code get(String)}, which asks Mojang on the
     * calling thread for a name it does not hold ({@code CachedUserNameToIdResolver.java:118}). A
     * resolver that is not vanilla's is not peeked: its names take the lookup path, which never
     * blocks the server.
     */
    public static Optional<NameAndId> cached(final UserNameToIdResolver cache, final String name) {
        if (!(cache instanceof CachedUserNameToIdResolver vanilla)) {
            return Optional.empty();
        }
        final String key = name.toLowerCase(Locale.ROOT);
        final CachedUserNameToIdResolver.GameProfileInfo info = vanilla.profilesByName.get(key);
        if (info == null) {
            return Optional.empty();
        }
        // An expired entry is dropped and looked up again
        // (CachedUserNameToIdResolver.java:106-110).
        if (System.currentTimeMillis() >= info.expirationDate().getTime()) {
            // A rename may already have installed a fresher record under the same UUID.
            // Only the UUID index backs usercache.json.
            vanilla.profilesByName.remove(key, info);
            if (vanilla.profilesByUUID.remove(info.nameAndId().id(), info)) {
                vanilla.save();
            }
            return Optional.empty();
        }
        // Vanilla's get bumps the entry's access (:115) so usercache.json keeps the names in use
        // (:172, :181-184); without it a name only ever read here can fall out of the top 1000.
        info.setLastAccess(vanilla.getNextOperation());
        return Optional.of(info.nameAndId());
    }

    /**
     * Replaces the cache probe for {@code server} until {@link #reset}. A test's stub lives here.
     */
    public static void install(final MinecraftServer server, final ICacheProbe probe) {
        synchronized (PROBES) {
            PROBES.put(server, probe);
        }
    }

    public static void reset(final MinecraftServer server) {
        synchronized (PROBES) {
            PROBES.remove(server);
        }
    }
}
