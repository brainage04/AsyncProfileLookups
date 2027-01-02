package io.github.brainage04.asyncprofilelookups;

import io.github.brainage04.asyncprofilelookups.command.AsyncProfileHook;
import io.github.brainage04.brainagelib.lookup.NameLookup;
import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Server-side setup for the Async Profile Lookups showcase film. */
public final class AsyncProfileLookupsFilmServer {
    public static final String LOOKED_UP_NAME = "AplFilmNobody";

    private static final Logger LOGGER = LoggerFactory.getLogger("AsyncProfileLookupsFilm");
    private static final UUID LOOKED_UP_ID =
            UUID.fromString("5a4b3c2d-1e0f-4a9b-8c7d-6e5f4a3b2c1d");
    private static final int LOOKUP_DELAY_MILLIS = 3000;

    private static ExecutorService lookupWorker;

    private AsyncProfileLookupsFilmServer() {}

    /** Builds a small fenced animal pen in front of the flat world spawn. */
    public static void buildStage(final MinecraftServer server) {
        ClientGameTestScenes.holdNoon(server);
        final ServerLevel level = server.overworld();
        final BlockPos spawn = level.getRespawnData().pos();
        final int ground =
                level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
        final int x = spawn.getX();
        final int z = spawn.getZ();
        final int fenceY = ground;

        fill(server, x - 6, fenceY - 1, z + 2, x + 6, fenceY - 1, z + 12, "minecraft:grass_block");
        fill(server, x - 5, fenceY, z + 3, x + 5, fenceY, z + 3, "minecraft:oak_fence");
        fill(server, x - 5, fenceY, z + 11, x + 5, fenceY, z + 11, "minecraft:oak_fence");
        fill(server, x - 5, fenceY, z + 3, x - 5, fenceY, z + 11, "minecraft:oak_fence");
        fill(server, x + 5, fenceY, z + 3, x + 5, fenceY, z + 11, "minecraft:oak_fence");

        setBlock(server, x - 4, fenceY, z + 9, "minecraft:hay_block");
        setBlock(server, x + 4, fenceY, z + 9, "minecraft:hay_block");
        setBlock(server, x + 3, fenceY, z + 5, "minecraft:chest[facing=north]");
        // A water trough makes the livestock gather in view.
        setBlock(server, x - 3, fenceY, z + 5, "minecraft:water[level=0]");

        summon(server, "minecraft:pig", x - 2, fenceY, z + 7);
        summon(server, "minecraft:pig", x + 1, fenceY, z + 8);
        summon(server, "minecraft:sheep", x - 3, fenceY, z + 9);
        summon(server, "minecraft:sheep", x + 2, fenceY, z + 6);
        summon(server, "minecraft:cow", x, fenceY, z + 9);
        summon(server, "minecraft:chicken", x - 1, fenceY, z + 4);
        summon(server, "minecraft:chicken", x + 4, fenceY, z + 7);
    }

    /** Moves the joined player behind the pen, looking down at it. */
    public static void preparePlayer(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final BlockPos spawn = level.getRespawnData().pos();
        final int ground =
                level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
        final ServerPlayer player = ClientGameTestScenes.player(server);
        server.getPlayerList().deop(new NameAndId(LOOKED_UP_ID, LOOKED_UP_NAME));
        server.getPlayerList().op(player.nameAndId());
        ClientGameTestScenes.teleport(
                player,
                level,
                new Vec3(spawn.getX() + 0.5D, ground, spawn.getZ() - 1.5D),
                0.0F,
                18.0F);
    }

    /**
     * Installs a slow fake profile lookup. {@code synchronous} runs the lookup on the server
     * thread, which is vanilla's blocking behaviour; otherwise it runs on a worker thread.
     */
    public static void installSlowLookup(final MinecraftServer server, final boolean synchronous) {
        // The test's own cache probe keeps the name unknown, so both stages perform a lookup.
        AsyncProfileHook.install(server, (ignored, name) -> Optional.empty());
        final Executor worker = synchronous ? Runnable::run : lookupWorker();
        NameLookup.install(
                server,
                new NameLookup(
                        AsyncProfileLookupsFilmServer::slowAnswer,
                        worker,
                        server::execute,
                        server::isSameThread,
                        LOGGER));
    }

    /** Removes the filmed operator between stages so the second /op grants it again. */
    public static void deopFilmedOperator(final MinecraftServer server) {
        server.getPlayerList().deop(new NameAndId(LOOKED_UP_ID, LOOKED_UP_NAME));
    }

    public static void reset(final MinecraftServer server) {
        AsyncProfileHook.reset(server);
        NameLookup.reset(server);
        if (lookupWorker != null) {
            lookupWorker.shutdownNow();
            lookupWorker = null;
        }
    }

    private static NameLookup.Answer slowAnswer(final String name) {
        if (!LOOKED_UP_NAME.equalsIgnoreCase(name)) {
            return new NameLookup.Answer(NameLookup.EnumStatus.NOT_FOUND, null);
        }
        try {
            Thread.sleep(LOOKUP_DELAY_MILLIS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return new NameLookup.Answer(NameLookup.EnumStatus.FAILED, null);
        }
        return new NameLookup.Answer(
                NameLookup.EnumStatus.FOUND, new NameAndId(LOOKED_UP_ID, LOOKED_UP_NAME));
    }

    private static synchronized ExecutorService lookupWorker() {
        if (lookupWorker == null) {
            lookupWorker =
                    Executors.newSingleThreadExecutor(
                            runnable -> {
                                final Thread thread =
                                        new Thread(runnable, "AsyncProfileLookups film lookup");
                                thread.setDaemon(true);
                                return thread;
                            });
        }
        return lookupWorker;
    }

    private static void fill(
            final MinecraftServer server,
            final int x1,
            final int y1,
            final int z1,
            final int x2,
            final int y2,
            final int z2,
            final String block) {
        ClientGameTestScenes.runCommand(
                server,
                "fill " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2 + " " + block);
    }

    private static void setBlock(
            final MinecraftServer server,
            final int x,
            final int y,
            final int z,
            final String block) {
        ClientGameTestScenes.runCommand(server, "setblock " + x + " " + y + " " + z + " " + block);
    }

    private static void summon(
            final MinecraftServer server,
            final String entity,
            final int x,
            final int y,
            final int z) {
        ClientGameTestScenes.runCommand(server, "summon " + entity + " " + x + " " + y + " " + z);
    }
}
