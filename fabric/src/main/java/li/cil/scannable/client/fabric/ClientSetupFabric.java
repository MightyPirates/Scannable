/* SPDX-License-Identifier: MIT */

package li.cil.scannable.client.fabric;

import li.cil.scannable.api.API;
import li.cil.scannable.client.ScanManager;
import li.cil.scannable.client.gui.ConfigurableBlockScannerModuleContainerScreen;
import li.cil.scannable.client.gui.ConfigurableEntityScannerModuleContainerScreen;
import li.cil.scannable.client.gui.ScannerContainerScreen;
import li.cil.scannable.client.renderer.OverlayRenderer;
import li.cil.scannable.client.renderer.ScannerRenderer;
import li.cil.scannable.common.container.Containers;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

public final class ClientSetupFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuScreens.register(Containers.SCANNER_CONTAINER.get(), ScannerContainerScreen::new);
        MenuScreens.register(Containers.BLOCK_MODULE_CONTAINER.get(), ConfigurableBlockScannerModuleContainerScreen::new);
        MenuScreens.register(Containers.ENTITY_MODULE_CONTAINER.get(), ConfigurableEntityScannerModuleContainerScreen::new);

        ClientTickEvents.END_CLIENT_TICK.register(instance -> ScanManager.tick());

        LevelRenderEvents.END_MAIN.register(context -> {
            final CameraRenderState camera = context.levelState().cameraRenderState;
            final float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
            ScannerRenderer.render(camera);
            ScanManager.renderLevel(camera, partialTick);
        });

        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(API.MOD_ID, "scan_results"),
            (graphics, tickCounter) -> ScanManager.extractHud(graphics, tickCounter.getGameTimeDeltaPartialTick(false)));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(API.MOD_ID, "scanner_progress"),
            (graphics, tickCounter) -> OverlayRenderer.extract(graphics, tickCounter.getGameTimeDeltaPartialTick(false)));
    }
}
