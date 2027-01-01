package io.github.brainage04.asyncprofilelookups.neoforge;

import io.github.brainage04.asyncprofilelookups.AsyncProfileLookups;
import net.neoforged.fml.common.Mod;

@Mod(AsyncProfileLookups.MOD_ID)
public final class AsyncProfileLookupsNeoForge {
    public AsyncProfileLookupsNeoForge() {
        AsyncProfileLookups.initialize();
    }
}
