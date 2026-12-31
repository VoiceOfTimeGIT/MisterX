package io.github.voiceoftimegit.misterx;

import net.fabricmc.api.ClientModInitializer;

public final class MisterXClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MisterX.LOGGER.info("MisterX client initialized");
    }
}
