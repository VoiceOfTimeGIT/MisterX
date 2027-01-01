package io.github.voiceoftimegit.misterx;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MisterX implements ModInitializer {
    public static final String MOD_ID = "misterx";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        Archive.register();
        Hospital.register();
        Link.register();
        new Story();
        new ThirdDay();
        new FourthDay();
        new Finale();
        new Campaign();
        LOGGER.info("MisterX initialized");
    }
}
