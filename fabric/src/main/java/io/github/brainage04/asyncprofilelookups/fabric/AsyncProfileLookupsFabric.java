package io.github.brainage04.asyncprofilelookups.fabric;

import io.github.brainage04.asyncprofilelookups.AsyncProfileLookups;
import net.fabricmc.api.ModInitializer;

public final class AsyncProfileLookupsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        AsyncProfileLookups.initialize();
    }
}
