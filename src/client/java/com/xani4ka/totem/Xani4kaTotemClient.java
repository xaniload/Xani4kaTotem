package com.xani4ka.totem;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Xani4kaTotemClient implements ClientModInitializer {
    public static final String MOD_ID = "xani4ka_totem";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static TotemProfileService profileService;

    @Override
    public void onInitializeClient() {
        profileService = new TotemProfileService();
        profileService.initialize();
    }

    public static TotemProfileService getProfileService() {
        return profileService;
    }
}
