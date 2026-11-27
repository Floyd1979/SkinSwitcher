package com.divinitysreach.skinswitcher;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SkinSwitcherClient implements ClientModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("SkinSwitcher");

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof PauseScreen pause) || !pause.showsPauseMenu()) return;
            Screens.getWidgets(screen).add(
                Button.builder(Component.literal("Skins"), b -> client.setScreenAndShow(new SkinScreen(screen)))
                    .bounds(4, 4, 60, 20)
                    .build());
        });
        LOGGER.info("SkinSwitcher loaded");
    }
}
