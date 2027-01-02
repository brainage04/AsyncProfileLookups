package io.github.brainage04.asyncprofilelookups.forge;

import io.github.brainage04.asyncprofilelookups.AsyncProfileLookups;
import net.minecraftforge.fml.common.Mod;

@Mod(AsyncProfileLookups.MOD_ID)
public final class AsyncProfileLookupsForge {
    public AsyncProfileLookupsForge() {
        AsyncProfileLookups.initialize();
    }
}
