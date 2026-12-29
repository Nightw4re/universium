package com.universium.webcraft.exporter;

import com.universium.webcraft.loader.fml.ModList;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class WebCraftExporterMod implements ClientModInitializer {
    private final ExportSettings settings = new ExportSettings();
    private boolean openRequested;

    @Override
    public void onInitializeClient() {
        ModList.get().getModContainerById("webcraft_core").orElseThrow()
                .registerConfig(ModConfig.Type.CLIENT, settings.spec, ExportSettings.FILE_NAME);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(
                ClientCommands.literal("webcraft").then(ClientCommands.literal("export").executes(context -> {
                    if (Minecraft.getInstance().level == null) {
                        context.getSource().sendError(Component.literal("Load a Minecraft world before exporting previews."));
                        return 0;
                    }
                    openRequested = true;
                    return 1;
                }))));
        ClientTickEvents.END_CLIENT_TICK.register(this::openExportScreen);
        if (Boolean.getBoolean("webcraft.automaticExport")) {
            var run = new AutomaticPreviewExport(settings);
            ClientTickEvents.END_CLIENT_TICK.register(client -> run.tick());
        }
    }

    /** Called before every frame, from a mixin. */
    public static void exportFrame() {
        if (ClientCompat.screen(Minecraft.getInstance()) instanceof PreviewExportScreen screen) {
            screen.exportFrame();
        }
    }

    /** Whether replacing the current screen would interrupt an automatic export. */
    public static boolean protectsScreen(Object replacement) {
        return Boolean.getBoolean("webcraft.automaticExport")
                && ClientCompat.screen(Minecraft.getInstance()) instanceof PreviewExportScreen screen
                && replacement != screen && screen.isCapturingAutomatically();
    }

    private void openExportScreen(Minecraft minecraft) {
        if (!openRequested) {
            return;
        }
        openRequested = false;
        if (minecraft.level != null && minecraft.player != null) {
            ClientCompat.open(minecraft, new PreviewExportScreen(settings));
        }
    }
}
